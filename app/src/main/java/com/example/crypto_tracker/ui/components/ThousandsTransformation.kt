package com.example.crypto_tracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.crypto_tracker.format.groupThousands

/** Puts the thousands marks of the language in a number field while the user types. */
@Composable
internal fun rememberThousands(): VisualTransformation {
    val locale = appLocale()
    return remember(locale) {
        VisualTransformation { typed ->
            val grouped = groupThousands(typed.text, locale)
            TransformedText(AnnotatedString(grouped.text), object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = grouped.toShown(offset)
                override fun transformedToOriginal(offset: Int) = grouped.toTyped(offset)
            })
        }
    }
}
