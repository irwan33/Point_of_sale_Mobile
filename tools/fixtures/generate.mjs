// Membuat fixture tes dari kode TypeScript asli repo POS (money.ts dan konstanta @pos/shared),
// supaya port Kotlin dites terhadap nilai web yang sebenarnya.
// Pakai: node --experimental-strip-types --no-warnings tools/fixtures/generate.mjs <path-repo-POS>
import { execSync } from 'node:child_process';
import { mkdirSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

const posRepo = path.resolve(process.argv[2] ?? '..');
const moneyPath = path.join(posRepo, 'packages/shared/src/utils/money.ts');
const { computeOrderTotals, roundTo, formatIDR } = await import(pathToFileURL(moneyPath).href);
const posCommit = execSync('git rev-parse --short HEAD', { cwd: posRepo }).toString().trim();

// PRNG deterministik (mulberry32) agar fixture bisa dibuat ulang persis.
let seed = 20261221;
const rand = () => {
  seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};
const pick = (list) => list[Math.floor(rand() * list.length)];
const int = (max) => Math.floor(rand() * max);

// computeOrderTotals: kasus tepi lalu acak.
const totalsInputs = [];
// Kolom uang di DB Decimal(14,2), jadi subtotal pecahan ikut dites.
const edgeSubtotals = [0, 1, 5, 15, 25, 50, 99, 100, 150, 250, 333, 1_005, 4_950, 22_000, 99_999, 100_000, 1_234_567, 999_999_999, -1, -5_000, 0.3, 1_500.5, 25_500.25, 33_333.33, 99_999.99, 0.1 + 0.2];
const rates = [0, 2.5, 5, 7.5, 10, 11, 12.5, 15, 33.3];
const discounts = [0, 1, 5, 10, 12.5, 15, 33, 50, 99, 100];
const roundings = [0, 1, 50, 100, 500, 1000, -100];
for (const subtotal of edgeSubtotals) {
  for (const rounding of [0, 100, 500, 1000]) {
    totalsInputs.push({ subtotal, discountPercent: pick(discounts), serviceRate: pick(rates), taxRate: pick(rates), rounding });
  }
}
for (let i = 0; i < 196; i += 1) {
  totalsInputs.push({
    subtotal: pick([int(1_000), int(100_000), int(5_000_000), int(100) * 500, int(40) * 1_000 + 500]),
    discountPercent: pick(discounts),
    serviceRate: pick(rates),
    taxRate: pick(rates),
    rounding: pick(roundings),
  });
}
const totals = totalsInputs.map((input) => ({ input, output: computeOrderTotals(input) }));

// roundTo: nilai .5 positif dan negatif serta langkah 0/negatif.
const roundToCases = [];
for (const value of [0, 49, 50, 51, 149, 150, 250, 251, 103_950, 103_240, 1_234, -49, -50, -51, -150, -250, -251, 2.5, -2.5, 0.5, -0.5, 1.5, 499.5]) {
  for (const step of [0, -1, 1, 10, 100, 500, 1000]) roundToCases.push({ value, step, output: roundTo(value, step) });
}

// formatIDR: pemisah ribuan id-ID, pembulatan desimal, dan negatif.
const formatCases = [0, 1, 12, 999, 1_000, 1_001, 22_000, 99_999, 100_000, 1_250_500, 12_345_678, 999_999_999_999, -1, -999, -1_000, -1_234_567, 0.4, 0.5, 1.5, 2.5, -0.5, -1.5, -2.5, 999.5, 1_234.49, -0, 0.49999999999999994]
  .map((value) => ({ value, output: formatIDR(value) }));

// Harga baris Kasir (apps/web/app/app/pos/page.tsx, addLine dan subtotal): rumus disalin persis dari sana.
const cartCases = [];
for (let i = 0; i < 60; i += 1) {
  const lines = Array.from({ length: 1 + int(5) }, () => ({
    price: pick([0, 5_000, 18_000, 22_000, 25_500, int(100) * 1_000, 1_500.5, 0.1, 12_345.67]),
    modifierPrices: Array.from({ length: int(4) }, () => pick([0, 2_000, 3_000, 5_000, 7_500, 0.2, 2_500.25])),
    quantity: 1 + int(12),
  }));
  const unitPrices = lines.map((line) => line.price + line.modifierPrices.reduce((total, price) => total + price, 0));
  const subtotal = lines.reduce((total, line, index) => total + unitPrices[index] * line.quantity, 0);
  cartCases.push({ lines, unitPrices, subtotal });
}

// Input diskon Kasir (pos/page.tsx, tombol "Diskon %"): rumus disalin persis. Input type=number hanya memberi
// string angka valid atau "" (browser), jadi kasusnya dibatasi ke bentuk itu.
const discountCases = ['', '0', '10', '12.5', '100', '150', '-5', '007', '1e1', '12.', '.5', '33.3333', '99.99', '0.1', '2.50', '1e2', '5e-1']
  .map((input) => { const next = Math.max(0, Math.min(100, Number(input) || 0)); return { input, value: next, text: String(next) }; });
// Refund saat ubah item (orders/page.tsx, ItemEditModal): paid ? order.total - updated.total : 0.
const refundCases = [[true, 50_000, 28_000], [true, 25_500.5, 0.3], [true, 0.3, 0.1], [false, 50_000, 28_000], [true, 28_000, 50_000], [true, 104_000, 104_000]]
  .map(([paid, before, after]) => ({ paid, before, after, refund: paid ? before - after : 0 }));

// Statistik omzet Beranda (home/page.tsx, RevenueOverview): rumus disalin persis.
const revenueStats = (daily, revenueToday, paidCount) => {
  const today = daily[daily.length - 1]?.revenue ?? revenueToday;
  const yesterday = daily[daily.length - 2]?.revenue ?? 0;
  const change = yesterday > 0 ? Math.round(((today - yesterday) / yesterday) * 100) : null;
  const best = Math.max(today, ...daily.map((point) => point.revenue));
  const bestPercent = best > 0 ? Math.round((today / best) * 100) : 0;
  const average = paidCount > 0 ? Math.round(revenueToday / paidCount) : 0;
  return { today, change, best, bestPercent, average };
};
const statsCases = [
  [[], 0, 0], [[], 150_000, 3], [[100_000], 100_000, 4], [[80_000, 100_000], 100_000, 7], [[100_000, 80_000], 80_000, 3],
  [[0, 50_000], 50_000, 1], [[120_000, 90_000, 105_000], 105_000, 6], [[33_333.5, 66_667.25], 66_667.25, 3], [[100_000, 50_250], 50_250, 2],
  [[200_000, 0], 0, 0], [[1, 3], 3, 2], [[3, 1], 1, 1],
].map(([revenues, revenueToday, paidCount]) => ({ revenues, revenueToday, paidCount, out: revenueStats(revenues.map((revenue) => ({ revenue })), revenueToday, paidCount) }));

// Closing harian (apps/web/app/app/reports/page.tsx dan closing-receipt.tsx): rumus disalin persis.
// Input type=number memberi "" untuk teks yang bukan angka, jadi nilai tidak valid dikirim sebagai "".
const NUMBER_INPUT = /^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$/;
const browserValue = (input) => (NUMBER_INPUT.test(input) ? input : '');
const rp = (value) => formatIDR(value).replace(/\s/g, ' ');
const receiptNum = (value) => Math.round(value).toLocaleString('id-ID');
const closingCash = (cashSales, openingInput, countedInput) => {
  const opening = browserValue(openingInput);
  const counted = browserValue(countedInput);
  const expected = (Number(opening) || 0) + cashSales;
  const difference = counted === '' ? null : Number(counted) - expected;
  const label = difference === null ? null : difference === 0 ? 'Sesuai (Rp 0)' : `${difference > 0 ? 'Lebih' : 'Kurang'} ${rp(Math.abs(difference))}`;
  const receiptCounted = counted === '' ? null : Number(counted);
  const receiptOpening = Number(opening) || 0;
  const receiptExpected = receiptOpening + cashSales;
  const selisih = receiptCounted === null ? '-' : receiptCounted - receiptExpected < 0 ? `(${receiptNum(receiptExpected - receiptCounted)})` : receiptNum(receiptCounted - receiptExpected);
  return { expected, difference, label, receiptExpected: receiptNum(receiptExpected), receiptCounted: receiptCounted === null ? '-' : receiptNum(receiptCounted), selisih, receiptOpening: receiptNum(receiptOpening) };
};
const closingCashCases = [
  [0, '', ''], [50_000, '', ''], [50_000, '100000', ''], [50_000, '100000', '150000'], [50_000, '100000', '149500'], [50_000, '100000', '151000.5'],
  [28_000.5, '0', '28000'], [28_000.5, '', '28001'], [0, 'abc', '0'], [10_000, '.', '1e4'], [10_000, '-5000', '5000'], [0.1, '0.2', '0.3'],
  [1_234_567, '250000', '1484567'], [99_999.99, '', '99999.49'], [32_000, '007', '32007'], [0, '', '.5'],
].map(([cashSales, opening, counted]) => ({ cashSales, opening, counted, out: closingCash(cashSales, opening, counted) }));
const sharePercent = (amount, total) => (total ? Math.round((amount / total) * 100) : 0);
const shareCases = [[0, 0], [10, 0], [32_000, 32_000], [1, 3], [2, 3], [1, 8], [5, 200], [50_250, 100_500], [33_333, 100_000], [0.5, 1], [-100, 1_000]]
  .map(([amount, total]) => ({ amount, total, out: sharePercent(amount, total) }));
const closingTotal = (amounts, adjustment, all) => amounts.reduce((sum, amount) => sum + amount, 0) + (all ? adjustment : 0);
const closingTotalCases = [[[], 0, true], [[22_000, 30_000], -5_000, true], [[22_000, 30_000], -5_000, false], [[0.1, 0.2], 0.3, true], [[25_500.25, 1_500.5], 0, true], [[100], -100.5, true]]
  .map(([amounts, adjustment, all]) => ({ amounts, adjustment, all, out: closingTotal(amounts, adjustment, all) }));
const receiptNumCases = [0, 1, 999, 1_000, 1_234_567, 0.5, 1.5, -0.4, -0.5, -1_500, 99_999.5].map((value) => ({ value, out: receiptNum(value) }));

const num = (value) => {
  if (Object.is(value, -0)) return '-0.0';
  return Number.isInteger(value) ? `${value}.0` : `${value}`;
};
const str = (value) => JSON.stringify(value).replace(/\$/g, '\\$');
const out = `// DIBUAT OTOMATIS oleh tools/fixtures/generate.mjs dari repo POS commit ${posCommit}. Jangan diedit manual.
package com.ubykasir.pos.core.money

internal object MoneyFixtures {
    const val SOURCE_COMMIT = "${posCommit}"

    // subtotal, discountPercent, serviceRate, taxRate, rounding -> subtotal, discount, service, tax, roundingAmount, total
    val totals: List<Pair<DoubleArray, DoubleArray>> = listOf(
${totals.map(({ input: i, output: o }) => `        doubleArrayOf(${[i.subtotal, i.discountPercent, i.serviceRate, i.taxRate, i.rounding].map(num).join(', ')}) to doubleArrayOf(${[o.subtotal, o.discountAmount, o.serviceAmount, o.taxAmount, o.roundingAmount, o.total].map(num).join(', ')}),`).join('\n')}
    )

    // value, step, hasil
    val roundTo: List<DoubleArray> = listOf(
${roundToCases.map((c) => `        doubleArrayOf(${num(c.value)}, ${num(c.step)}, ${num(c.output)}),`).join('\n')}
    )

    // omzet harian, omzet hari ini (kpi), jumlah lunas -> hari ini, perubahan % (null), tertinggi, % hari terbaik, rata-rata
    val revenueStats: List<RevenueStatsCase> = listOf(
${statsCases.map((c) => `        RevenueStatsCase(listOf(${c.revenues.map(num).join(', ')}), ${num(c.revenueToday)}, ${c.paidCount}, ${num(c.out.today)}, ${c.out.change === null ? 'null' : num(c.out.change)}, ${num(c.out.best)}, ${num(c.out.bestPercent)}, ${num(c.out.average)}),`).join('\n')}
    )

    // input, nilai diskon, teks yang ditampilkan ulang
    val discountInputs: List<Triple<String, Double, String>> = listOf(
${discountCases.map((c) => `        Triple(${str(c.input)}, ${num(c.value)}, ${str(c.text)}),`).join('\n')}
    )

    // sudah dibayar, total sebelum, total sesudah -> refund
    val itemRefunds: List<Pair<Triple<Boolean, Double, Double>, Double>> = listOf(
${refundCases.map((c) => `        Triple(${c.paid}, ${num(c.before)}, ${num(c.after)}) to ${num(c.refund)},`).join('\n')}
    )

    // kas tunai, modal awal, hitung aktual -> diharapkan, selisih (null), label, struk: diharapkan, aktual, selisih, modal
    val closingCash: List<ClosingCashCase> = listOf(
${closingCashCases.map((c) => `        ClosingCashCase(${num(c.cashSales)}, ${str(c.opening)}, ${str(c.counted)}, ${num(c.out.expected)}, ${c.out.difference === null ? 'null' : num(c.out.difference)}, ${c.out.label === null ? 'null' : str(c.out.label)}, ${str(c.out.receiptExpected)}, ${str(c.out.receiptCounted)}, ${str(c.out.selisih)}, ${str(c.out.receiptOpening)}),`).join('\n')}
    )

    // jumlah metode, total -> persen kartu metode
    val methodShare: List<DoubleArray> = listOf(
${shareCases.map((c) => `        doubleArrayOf(${num(c.amount)}, ${num(c.total)}, ${num(c.out)}),`).join('\n')}
    )

    // subtotal entri, penyesuaian, kategori Semua -> Total Closing
    val closingTotal: List<Pair<Triple<List<Double>, Double, Boolean>, Double>> = listOf(
${closingTotalCases.map((c) => `        Triple(listOf<Double>(${c.amounts.map(num).join(', ')}), ${num(c.adjustment)}, ${c.all}) to ${num(c.out)},`).join('\n')}
    )

    // angka struk tutup kasir: Math.round(v).toLocaleString('id-ID')
    val receiptNumber: List<Pair<Double, String>> = listOf(
${receiptNumCases.map((c) => `        ${num(c.value)} to ${str(c.out)},`).join('\n')}
    )

    val formatIDR: List<Pair<Double, String>> = listOf(
${formatCases.map((c) => `        ${num(c.value)} to ${str(c.output)},`).join('\n')}
    )

    // tiap baris: harga, harga modifier, jumlah; lalu harga satuan per baris dan subtotal keranjang
    val cart: List<CartCase> = listOf(
${cartCases.map((c) => `        CartCase(listOf(${c.lines.map((l) => `CartCaseLine(${num(l.price)}, listOf(${l.modifierPrices.map(num).join(', ')}), ${l.quantity})`).join(', ')}), listOf(${c.unitPrices.map(num).join(', ')}), ${num(c.subtotal)}),`).join('\n')}
    )
}

internal data class ClosingCashCase(
    val cashSales: Double, val opening: String, val counted: String, val expected: Double, val difference: Double?, val label: String?,
    val receiptExpected: String, val receiptCounted: String, val receiptDifference: String, val receiptOpening: String,
)
internal data class RevenueStatsCase(val revenues: List<Double>, val revenueToday: Double, val paidCount: Int, val today: Double, val change: Double?, val best: Double, val bestPercent: Double, val average: Double)
internal data class CartCaseLine(val price: Double, val modifierPrices: List<Double>, val quantity: Int)
internal data class CartCase(val lines: List<CartCaseLine>, val unitPrices: List<Double>, val subtotal: Double)
`;
const target = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../../shared/src/commonTest/kotlin/com/ubykasir/pos/core/money/MoneyFixtures.kt');
writeFileSync(target, out);
const moneyCount = (`closing ${closingCashCases.length}/${shareCases.length}/${closingTotalCases.length}/${receiptNumCases.length}, stats ${statsCases.length}, discount ${discountCases.length}, refund ${refundCases.length}, totals ${totals.length}, roundTo ${roundToCases.length}, formatIDR ${formatCases.length}, cart ${cartCases.length} `);

// Konstanta domain yang dipakai layar staf.
const constants = path.join(posRepo, 'packages/shared/src/constants');
const load = async (name) => import(pathToFileURL(path.join(constants, `${name}.ts`)).href);
const roles = await load('roles');
const order = await load('order');
const channels = await load('channels');
const stock = await load('stock');
const settings = await load('settings');
const lists = {
  STAFF_ROLES: roles.STAFF_ROLES, STAFF_TABS: roles.STAFF_TABS, ORDER_TYPES: order.ORDER_TYPES,
  ONLINE_PLATFORMS: order.ONLINE_PLATFORMS, ORDER_STATUSES: order.ORDER_STATUSES, PAYMENT_STATUSES: order.PAYMENT_STATUSES,
  PAYMENT_METHODS: order.PAYMENT_METHODS, ACTIVE_ORDER_STATUSES: order.ACTIVE_ORDER_STATUSES,
  TERMINAL_ORDER_STATUSES: order.TERMINAL_ORDER_STATUSES, ORDER_PAYMENT_PENDING_STATUSES: order.ORDER_PAYMENT_PENDING_STATUSES,
  ORDER_CHANNELS: channels.ORDER_CHANNELS, CANCEL_REASONS: stock.CANCEL_REASONS, HOME_VIEWS: settings.HOME_VIEWS,
  TABLE_AREAS: settings.TABLE_AREAS,
};
const maps = {
  STAFF_TAB_LABELS: roles.STAFF_TAB_LABELS, STAFF_ROLE_LABELS: roles.STAFF_ROLE_LABELS, STAFF_ROLE_HOME: roles.STAFF_ROLE_HOME,
  ORDER_TYPE_LABELS: order.ORDER_TYPE_LABELS, ONLINE_PLATFORM_LABELS: order.ONLINE_PLATFORM_LABELS,
  ORDER_STATUS_LABELS: order.ORDER_STATUS_LABELS, PAYMENT_STATUS_LABELS: order.PAYMENT_STATUS_LABELS,
  PAYMENT_METHOD_LABELS: order.PAYMENT_METHOD_LABELS, NEXT_ORDER_STATUS: order.NEXT_ORDER_STATUS,
  NEXT_ORDER_STATUS_LABELS: order.NEXT_ORDER_STATUS_LABELS, ORDER_CHANNEL_LABELS: channels.ORDER_CHANNEL_LABELS,
  HOME_VIEW_LABELS: settings.HOME_VIEW_LABELS, TABLE_AREA_LABELS: settings.TABLE_AREA_LABELS,
};
const listMaps = {
  STAFF_ROLE_TABS: Object.fromEntries(Object.entries(roles.STAFF_ROLE_TABS).filter(([, tabs]) => tabs !== null)),
  STAFF_PERMISSIONS: roles.STAFF_PERMISSIONS, ORDER_STATUS_TRANSITIONS: order.ORDER_STATUS_TRANSITIONS,
};
const allRoleNull = Object.entries(roles.STAFF_ROLE_TABS).filter(([, tabs]) => tabs === null).map(([role]) => role);
const kList = (values) => `listOf(${values.map(str).join(', ')})`;
const kMap = (entries) => `mapOf(${Object.entries(entries).map(([k, v]) => `${str(k)} to ${typeof v === 'string' ? str(v) : kList(v)}`).join(', ')})`;
const domainOut = `// DIBUAT OTOMATIS oleh tools/fixtures/generate.mjs dari repo POS commit ${posCommit}. Jangan diedit manual.
package com.ubykasir.pos.core.model

internal object DomainFixtures {
    val lists: Map<String, List<String>> = mapOf(
${Object.entries(lists).map(([k, v]) => `        ${str(k)} to ${kList(v)},`).join('\n')}
    )
    val maps: Map<String, Map<String, String>> = mapOf(
${Object.entries(maps).map(([k, v]) => `        ${str(k)} to ${kMap(v)},`).join('\n')}
    )
    val listMaps: Map<String, Map<String, List<String>>> = mapOf(
${Object.entries(listMaps).map(([k, v]) => `        ${str(k)} to ${kMap(v)},`).join('\n')}
    )

    /** Peran dengan STAFF_ROLE_TABS = null (semua tab). */
    val rolesWithAllTabs = ${kList(allRoleNull)}
    const val STORE_MEMBER_PIN_LENGTH = ${settings.STORE_MEMBER_PIN_LENGTH}
}
`;
const domainTarget = path.resolve(path.dirname(target), '../model/DomainFixtures.kt');
writeFileSync(domainTarget, domainOut);
console.log(`${moneyCount}; domain lists ${Object.keys(lists).length}, maps ${Object.keys(maps).length + Object.keys(listMaps).length}`);

// Format tanggal/jam id-ID (apps/web/lib/format.ts). Web memakai zona waktu perangkat; fixture dibuat untuk dua zona.
const format = await import(pathToFileURL(path.join(posRepo, 'apps/web/lib/format.ts')).href);
const instants = [
  '2026-12-21T07:30:00.000Z', '2026-12-17T15:53:00Z', '2026-01-01T00:00:00Z', '2026-12-31T16:59:59Z', '2026-12-31T17:00:00Z',
  '2026-02-28T23:05:09Z', '2026-03-09T03:04:05Z', '2026-05-15T12:00:00Z', '2026-08-17T17:45:00Z', '2026-10-05T09:09:00Z',
  '2026-06-30T23:59:59.999Z', '2026-11-11T11:11:11Z',
];
const dateCases = [];
for (const zone of ['Asia/Jakarta', 'Asia/Makassar', 'UTC']) {
  process.env.TZ = zone;
  for (const iso of instants) {
    dateCases.push({ zone, iso, dateTime: format.formatDateTime(iso), time: format.formatTime(iso), date: format.formatDate(iso) });
  }
}
// Laporan (reports/page.tsx longDate, closing-receipt.tsx stamp): disalin persis.
const longDate = (date) => new Date(`${date}T00:00:00`).toLocaleDateString('id-ID', { weekday: 'long', day: 'numeric', month: 'short', year: 'numeric' });
const stamp = (value) => `${value.toLocaleDateString('id-ID', { day: '2-digit', month: 'short', year: 'numeric' })}, ${value.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit', hour12: false }).replace('.', ':')}`;
const longDates = ['2026-12-21', '2026-01-01', '2026-05-03', '2026-08-17', '2026-02-28', '2027-09-30'].map((date) => ({ date, out: longDate(date) }));
const stampCases = [];
for (const zone of ['Asia/Jakarta', 'UTC']) {
  process.env.TZ = zone;
  for (const iso of instants) stampCases.push({ zone, iso, out: stamp(new Date(iso)) });
}
// Kategori dan item struk diurutkan dengan localeCompare(..., 'id').
const sortInput = ['Non-coffee', 'coffee', 'Coffee', 'Café', 'Cafe', 'Makanan', 'makanan ringan', 'Teh', 'teh', 'Áir', 'Air', 'Es Teh', 'Es teh', '10 Snack', '2 Snack', 'Zebra', 'Kopi Susu', 'Kopi-Susu'];
const sorted = [...sortInput].sort((a, b) => a.localeCompare(b, 'id'));
const initialsCases = ['Kopi Sore', 'kopi', '  Warung   Makan Bu Sri ', '', '   ', 'élan vital', 'a b c'].map((name) => ({ name, out: format.initials(name) }));
const formatOut = `// DIBUAT OTOMATIS oleh tools/fixtures/generate.mjs dari repo POS commit ${posCommit}. Jangan diedit manual.
package com.ubykasir.pos.core.format

internal object FormatFixtures {
    // zona, waktu ISO, formatDateTime, formatTime, formatDate
    val dates: List<List<String>> = listOf(
${dateCases.map((c) => `        listOf(${[c.zone, c.iso, c.dateTime, c.time, c.date].map(str).join(', ')}),`).join('\n')}
    )
    // tanggal closing -> "Senin, 21 Des 2026"
    val longDates: List<Pair<String, String>> = listOf(
${longDates.map((c) => `        ${str(c.date)} to ${str(c.out)},`).join('\n')}
    )
    // zona, waktu ISO, cap waktu struk "21 Des 2026, 14:30"
    val stamps: List<List<String>> = listOf(
${stampCases.map((c) => `        listOf(${[c.zone, c.iso, c.out].map(str).join(', ')}),`).join('\n')}
    )
    val sortInput: List<String> = listOf(${sortInput.map(str).join(', ')})
    val sortedId: List<String> = listOf(${sorted.map(str).join(', ')})
    val initials: List<Pair<String, String>> = listOf(
${initialsCases.map((c) => `        ${str(c.name)} to ${str(c.out)},`).join('\n')}
    )
}
`;
const formatTarget = path.resolve(path.dirname(target), '../format/FormatFixtures.kt');
mkdirSync(path.dirname(formatTarget), { recursive: true });
writeFileSync(formatTarget, formatOut);
console.log(`format dates ${dateCases.length}, long ${longDates.length}, stamps ${stampCases.length}, sort ${sortInput.length}, initials ${initialsCases.length}`);
