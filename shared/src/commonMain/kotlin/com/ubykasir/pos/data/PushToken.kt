package com.ubykasir.pos.data

/** Token push perangkat (FCM) dan platformnya ("ANDROID"/"IOS"); null bila push belum tersedia. */
expect suspend fun devicePushToken(): Pair<String, String>?
