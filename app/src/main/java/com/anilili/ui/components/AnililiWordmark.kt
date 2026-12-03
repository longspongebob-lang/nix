package com.anilili.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anilili.R

/**
 * The "NIX" header wordmark, drawn in the theme's accent.
 *
 * Shared so the phone and television headers cannot drift into two different logos.
 */
@Composable
fun AnililiWordmark(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.app_name)
    Text(
        text = "NIX",
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { contentDescription = label },
    )
}
