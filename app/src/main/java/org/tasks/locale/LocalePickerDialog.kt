package org.tasks.locale

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import org.tasks.R
import org.tasks.dialogs.DialogBuilder
import org.xmlpull.v1.XmlPullParser
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LocalePickerDialog : DialogFragment() {
    @Inject lateinit var dialogBuilder: DialogBuilder

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val locales = ArrayList<Locale>()
        val parser = resources.getXml(R.xml.locales_config)
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "locale") {
                    locales.add(
                        Locale.forLanguageTag(
                            parser.getAttributeValue(
                                "http://schemas.android.com/apk/res/android",
                                "name",
                            )
                        )
                    )
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }

        val collator = Collator.getInstance()
        locales.sortWith { first, second ->
            collator.compare(first.getDisplayName(first), second.getDisplayName(second))
        }
        val displayNames = locales.map { it.getDisplayName(it) }
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val selectedLocale = if (!appLocales.isEmpty) {
            appLocales[0] ?: resources.configuration.locales[0] ?: Locale.getDefault()
        } else {
            resources.configuration.locales[0] ?: Locale.getDefault()
        }
        // Prefer an exact BCP-47 match (for example pt-BR over generic pt).
        // Fall back to the closest available locale only when the device locale
        // is not one of the app's explicitly supported variants.
        val selectedIndex = findSelectedLocaleIndex(locales, selectedLocale)

        return dialogBuilder.newDialog()
            .setTitle(R.string.app_language)
            .setSingleChoiceItems(displayNames.toTypedArray(), selectedIndex) { dialog, which ->
                val selected = locales[which].toLanguageTag()
                parentFragmentManager.setFragmentResult(
                    REQUEST_KEY,
                    bundleOf(EXTRA_LOCALE to selected)
                )
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_LOCALE = "extra_locale"
        const val REQUEST_KEY = "locale_picker_result"

        fun newLocalePickerDialog(): LocalePickerDialog = LocalePickerDialog()
    }
}


internal fun findSelectedLocaleIndex(
    locales: List<Locale>,
    selectedLocale: Locale,
): Int {
    val exactTag = selectedLocale.toLanguageTag()
    locales.indexOfFirst {
        it.toLanguageTag().equals(exactTag, ignoreCase = true)
    }.takeIf { it >= 0 }?.let { return it }

    locales.indexOfFirst {
        it.language.equals(selectedLocale.language, ignoreCase = true) &&
            it.script.equals(selectedLocale.script, ignoreCase = true) &&
            it.country.equals(selectedLocale.country, ignoreCase = true)
    }.takeIf { it >= 0 }?.let { return it }

    return locales.indexOfFirst {
        it.language.equals(selectedLocale.language, ignoreCase = true) &&
            (it.script.isEmpty() || it.script.equals(selectedLocale.script, ignoreCase = true))
    }
}
