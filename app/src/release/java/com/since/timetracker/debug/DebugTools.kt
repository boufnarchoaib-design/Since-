package com.since.timetracker.debug

import androidx.compose.runtime.Composable
import com.since.timetracker.data.Moment

/** Release builds have no debug tools. See the debug source set for the real ones. */
object DebugTools {
    fun init() = Unit

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun Pane(
        moments: List<Moment>,
        onMomentsChange: (List<Moment>) -> Unit,
        onToast: (String) -> Unit
    ) = Unit
}
