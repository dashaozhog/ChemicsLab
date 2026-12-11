package com.example.chemicslab.ui.components

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/** One annotation = light + dark preview. Use it on every component and screen preview. */
@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class LightDarkPreviews
