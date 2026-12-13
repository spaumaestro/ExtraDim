package com.example.extradim

import android.content.Context

internal fun prefs(c: Context) = c.getSharedPreferences("extradim", Context.MODE_PRIVATE)
