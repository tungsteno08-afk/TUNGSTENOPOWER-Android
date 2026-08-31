package com.tungstenopower.app

import android.content.ContentResolver
import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactItem(
    val name: String,
    val phoneNumber: String
)

class PhoneContactsRepository(private val context: Context) {

    suspend fun getAllContacts(): List<ContactItem> = withContext(Dispatchers.IO) {
        val contactList = mutableListOf<ContactItem>()
        val contentResolver: ContentResolver = context.contentResolver
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (it.moveToNext()) {
                val name = it.getString(nameIndex) ?: "Sin nombre"
                val number = it.getString(numberIndex) ?: "Sin número"
                contactList.add(ContactItem(name, number))
            }
        }
        contactList.distinctBy { it.phoneNumber }
    }
}
