package com.ubykasir.pos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSLocale
import platform.UIKit.UIAction
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIColor
import platform.UIKit.UIDatePicker
import platform.UIKit.UIDatePickerMode
import platform.UIKit.UIDatePickerStyle
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.UIKit.navigationItem

@Composable
actual fun rememberNativePicker(): NativePicker {
    val host = LocalUIViewController.current
    return remember(host) { IosPicker(host) }
}

/** UIDatePicker dalam lembar (sheet) dengan tombol Batal/Pilih. */
@OptIn(ExperimentalForeignApi::class)
private class IosPicker(private val host: UIViewController) : NativePicker {
    private val calendar = NSCalendar.currentCalendar

    private fun date(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): NSDate? = calendar.dateFromComponents(NSDateComponents().apply {
        this.year = year.toLong(); this.month = month.toLong(); this.day = day.toLong(); this.hour = hour.toLong(); this.minute = minute.toLong()
    })

    private fun present(picker: UIDatePicker, onDone: (NSDate) -> Unit) {
        picker.locale = NSLocale(localeIdentifier = "id_ID")
        picker.backgroundColor = UIColor.whiteColor
        val content = UIViewController()
        content.view = picker
        val sheet = UINavigationController(rootViewController = content)
        content.navigationItem.leftBarButtonItem = UIBarButtonItem(primaryAction = UIAction.actionWithTitle("Batal", null, null) { sheet.dismissViewControllerAnimated(true, null) })
        content.navigationItem.rightBarButtonItem = UIBarButtonItem(primaryAction = UIAction.actionWithTitle("Pilih", null, null) {
            onDone(picker.date)
            sheet.dismissViewControllerAnimated(true, null)
        })
        var top = host
        while (top.presentedViewController != null) top = top.presentedViewController!!
        top.presentViewController(sheet, animated = true, completion = null)
    }

    override fun pickDate(initial: LocalDate, max: LocalDate?, onPick: (LocalDate) -> Unit) {
        val picker = UIDatePicker()
        picker.datePickerMode = UIDatePickerMode.UIDatePickerModeDate
        picker.preferredDatePickerStyle = UIDatePickerStyle.UIDatePickerStyleInline
        date(initial.year, initial.month.number, initial.day)?.let { picker.date = it }
        max?.let { picker.maximumDate = date(it.year, it.month.number, it.day, 23, 59) }
        present(picker) { chosen ->
            val c = calendar.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, fromDate = chosen)
            onPick(LocalDate(c.year.toInt(), c.month.toInt(), c.day.toInt()))
        }
    }

    override fun pickTime(hour: Int, minute: Int, onPick: (Int, Int) -> Unit) {
        val picker = UIDatePicker()
        picker.datePickerMode = UIDatePickerMode.UIDatePickerModeTime
        picker.preferredDatePickerStyle = UIDatePickerStyle.UIDatePickerStyleWheels
        date(2000, 1, 1, hour, minute)?.let { picker.date = it }
        present(picker) { chosen ->
            val c = calendar.components(NSCalendarUnitHour or NSCalendarUnitMinute, fromDate = chosen)
            onPick(c.hour.toInt(), c.minute.toInt())
        }
    }
}
