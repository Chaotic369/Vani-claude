package com.example.voiceassistant.device

import android.content.Context
import android.provider.ContactsContract

data class Contact(val name: String, val number: String)

sealed interface ContactResult {
    data object None : ContactResult
    data class Digits(val number: String) : ContactResult
    data class Single(val contact: Contact) : ContactResult
    data class Multiple(val contacts: List<Contact>) : ContactResult
}

class ContactsResolver(
    private val context: Context,
    private val aliasManager: AliasManager
) {

    /** Resolves a spoken name, alias or digit string to zero, one or several contacts. */
    fun resolve(spoken: String): ContactResult {
        val trimmed = spoken.trim()
        if (trimmed.isEmpty()) return ContactResult.None

        val aliased = aliasManager.resolve(trimmed) ?: trimmed
        val digits = aliased.filter { it.isDigit() || it == '+' }
        if (digits.length >= 5 && aliased.all { it.isDigit() || it in "+ -()" }) {
            return ContactResult.Digits(digits)
        }

        val matches = findMatches(aliased)
        return when {
            matches.isEmpty() -> ContactResult.None
            matches.size == 1 -> ContactResult.Single(matches[0])
            else -> {
                val exact = matches.filter { it.name.equals(aliased, ignoreCase = true) }
                if (exact.size == 1) ContactResult.Single(exact[0]) else ContactResult.Multiple(matches.take(5))
            }
        }
    }

    fun findMatches(query: String): List<Contact> {
        val q = query.trim().lowercase()
        val matches = ArrayList<Contact>()
        val cursor = try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
        } catch (_: SecurityException) {
            null
        } ?: return emptyList()
        cursor.use { c ->
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val name = if (nameIdx >= 0) c.getString(nameIdx)?.trim().orEmpty() else ""
                val num = if (numIdx >= 0) c.getString(numIdx)?.trim().orEmpty() else ""
                if (name.isNotEmpty() && num.isNotEmpty() && name.lowercase().contains(q)) {
                    matches.add(Contact(name, num))
                }
            }
        }
        return matches.distinctBy { "${it.name}:${it.number.filter { ch -> ch.isDigit() }}" }
    }

    /** All contact display names, used for speech vocabulary. */
    fun allNames(): List<String> = findMatches("").map { it.name }.distinct()
}
