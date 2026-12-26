package com.since.timetracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.since.timetracker.data.AttemptPolicy
import com.since.timetracker.data.Secrets
import com.since.timetracker.data.SecurityQuestions
import com.since.timetracker.ui.theme.SinceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Re-reads the remaining wait every second while there is one, and again after [attempts] changes. */
@Composable
internal fun rememberWait(attempts: Int, waitMillis: () -> Long): Long {
    var wait by remember { mutableLongStateOf(waitMillis()) }
    LaunchedEffect(attempts) {
        while (true) {
            wait = waitMillis()
            if (wait <= 0L) break
            delay(1000L)
        }
    }
    return wait
}

@Composable
private fun QuestionPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 48.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SinceIconButton(label = "←", onClick = onBack)
            Spacer(Modifier.width(14.dp))
            Text(title, fontFamily = FontFamily.Serif, fontSize = 24.sp, color = SinceTheme.colors.text)
        }
        Spacer(Modifier.height(18.dp))
        content()
    }
}

/** Answers are kept out of the saved state and of keyboard suggestions, because both store them. */
@Composable
private fun AnswerField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 80) onChange(it) },
        placeholder = { Text("Your answer") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        shape = RoundedCornerShape(14.dp),
        colors = sinceTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun QuestionSetupScreen(
    skipLabel: String?,
    onSave: suspend (List<Pair<String, String>>) -> Unit,
    onBack: () -> Unit
) {
    val c = SinceTheme.colors
    val scope = rememberCoroutineScope()
    val questions = remember {
        mutableStateListOf<String>().apply { addAll(SecurityQuestions.ALL.keys.take(SecurityQuestions.REQUIRED)) }
    }
    val answers = remember {
        mutableStateListOf<String>().apply { repeat(SecurityQuestions.REQUIRED) { add("") } }
    }
    var openMenu by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    QuestionPage(title = "Security questions", onBack = onBack) {
        Text(
            text = "If you forget your PIN, answering both lets you choose a new one. Pick answers that people who know you couldn\u2019t guess. Capital letters don\u2019t matter.",
            color = c.muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        repeat(SecurityQuestions.REQUIRED) { i ->
            Spacer(Modifier.height(20.dp))
            Text("Question ${i + 1}", color = c.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Box {
                Text(
                    text = "${SecurityQuestions.ALL[questions[i]]}  \u25BE",
                    color = c.text,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                        .clickable { openMenu = i }
                        .padding(horizontal = 14.dp, vertical = 15.dp)
                )
                DropdownMenu(expanded = openMenu == i, onDismissRequest = { openMenu = -1 }) {
                    // A question already used by the other slot isn't offered twice
                    SecurityQuestions.ALL.filterKeys { it == questions[i] || it !in questions }.forEach { (id, text) ->
                        DropdownMenuItem(
                            text = { Text(text) },
                            onClick = {
                                if (questions[i] != id) answers[i] = ""
                                questions[i] = id
                                openMenu = -1
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            AnswerField(answers[i]) {
                answers[i] = it
                error = null
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(error.orEmpty(), color = c.danger, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        SinceButton(
            text = if (busy) "Saving\u2026" else "Save",
            primary = true,
            onClick = {
                val clean = answers.map(Secrets::normalizeAnswer)
                when {
                    busy -> Unit
                    clean.any { it.length < SecurityQuestions.MIN_ANSWER_LENGTH } ->
                        error = "Answer both questions with at least ${SecurityQuestions.MIN_ANSWER_LENGTH} characters"
                    clean.distinct().size < clean.size -> error = "Use a different answer for each question"
                    else -> {
                        busy = true
                        scope.launch {
                            onSave(questions.zip(clean))
                            busy = false
                        }
                    }
                }
            }
        )
        if (skipLabel != null) {
            Spacer(Modifier.height(10.dp))
            SinceButton(text = skipLabel, onClick = onBack)
        }
    }
}

/** Shown from "Forgot PIN?". [onSubmit] returns an error to show, or null once the answers are right. */
@Composable
fun PinRecoveryScreen(
    questionIds: List<String>,
    waitMillis: () -> Long,
    onSubmit: suspend (List<String>) -> String?,
    onUseDeviceLock: (() -> Unit)?,
    onBack: () -> Unit
) {
    val c = SinceTheme.colors
    val scope = rememberCoroutineScope()
    val answers = remember { mutableStateListOf<String>().apply { questionIds.forEach { _ -> add("") } } }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var attempts by remember { mutableIntStateOf(0) }
    val wait = rememberWait(attempts, waitMillis)

    QuestionPage(title = "Reset PIN", onBack = onBack) {
        Text("Answer both questions to choose a new PIN.", color = c.muted, fontSize = 14.sp)
        questionIds.forEachIndexed { i, id ->
            Spacer(Modifier.height(20.dp))
            Text(SecurityQuestions.ALL[id] ?: "Question ${i + 1}", color = c.text, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            AnswerField(answers[i]) {
                answers[i] = it
                error = null
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (wait > 0L) "Too many attempts. Try again in ${AttemptPolicy.waitText(wait)}" else error.orEmpty(),
            color = c.danger,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        SinceButton(
            text = if (busy) "Checking\u2026" else "Continue",
            primary = wait <= 0L,
            onClick = {
                if (!busy && wait <= 0L) {
                    if (answers.any { it.isBlank() }) {
                        error = "Answer both questions"
                    } else {
                        busy = true
                        scope.launch {
                            error = onSubmit(answers.toList())
                            attempts++
                            busy = false
                        }
                    }
                }
            }
        )
        if (onUseDeviceLock != null) {
            Spacer(Modifier.height(10.dp))
            SinceButton(text = "Use phone\u2019s screen lock instead", onClick = onUseDeviceLock)
        }
    }
}
