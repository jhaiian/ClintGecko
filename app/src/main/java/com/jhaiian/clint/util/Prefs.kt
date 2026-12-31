package com.jhaiian.clint.util

import android.content.SharedPreferences

class BoolPref(val key: String, val default: Boolean)

operator fun SharedPreferences.get(pref: BoolPref): Boolean = getBoolean(pref.key, pref.default)

operator fun SharedPreferences.set(pref: BoolPref, value: Boolean) {
    edit().putBoolean(pref.key, value).apply()
}

class StringPref(val key: String, val default: String)

class EnumPref<E : Enum<E>>(val key: String, val default: E, private val values: List<E>, private val keyOf: (E) -> String) {
    fun decode(raw: String?): E = values.firstOrNull { keyOf(it) == raw } ?: default
    fun encode(value: E): String = keyOf(value)
}

operator fun <E : Enum<E>> SharedPreferences.get(pref: EnumPref<E>): E = pref.decode(getString(pref.key, null))

operator fun <E : Enum<E>> SharedPreferences.set(pref: EnumPref<E>, value: E) {
    edit().putString(pref.key, pref.encode(value)).apply()
}

operator fun SharedPreferences.get(pref: StringPref): String = getString(pref.key, pref.default) ?: pref.default

operator fun SharedPreferences.set(pref: StringPref, value: String) {
    edit().putString(pref.key, value).apply()
}

class IntPref(val key: String, val default: Int)

operator fun SharedPreferences.get(pref: IntPref): Int = getInt(pref.key, pref.default)

operator fun SharedPreferences.set(pref: IntPref, value: Int) {
    edit().putInt(pref.key, value).apply()
}

class LongPref(val key: String, val default: Long)

operator fun SharedPreferences.get(pref: LongPref): Long = getLong(pref.key, pref.default)

operator fun SharedPreferences.set(pref: LongPref, value: Long) {
    edit().putLong(pref.key, value).apply()
}
