package com.personeltakip.app.domain

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag

object NfcTagReader {

    fun isNfcAvailable(activity: Activity): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity)
        return adapter != null && adapter.isEnabled
    }

    /**
     * Modern Android ve iOS cihazların HCE/cüzdan modunda ürettiği 4 byte'lık 08 ön ekli
     * rastgele (dinamik) kimlikleri tespit eder.
     */
    fun isDynamicPhoneUid(uidHex: String): Boolean {
        val clean = uidHex.trim().uppercase()
        return clean.length == 8 && clean.startsWith("08")
    }

    fun enableReaderMode(
        activity: Activity,
        onTagUid: (String) -> Unit
    ) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

        adapter.enableReaderMode(
            activity,
            { tag: Tag ->
                val uidHex = tag.id.joinToString("") { "%02X".format(it) }
                if (uidHex.isNotBlank()) {
                    activity.runOnUiThread { onTagUid(uidHex) }
                }
            },
            flags,
            null
        )
    }

    fun disableReaderMode(activity: Activity) {
        NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
    }
}
