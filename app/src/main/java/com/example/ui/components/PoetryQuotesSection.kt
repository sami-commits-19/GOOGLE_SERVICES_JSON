package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.FrauncesFontFamily
import kotlin.random.Random

@Immutable
data class FamousPoetryQuote(
    val id: String,
    val line: String,
    val poet: String,
    val work: String,
    val language: String, // "BN" or "EN"
    val startColorHex: Long,
    val endColorHex: Long
)

object FamousPoetryQuotes {
    val ALL: List<FamousPoetryQuote> = listOf(
        FamousPoetryQuote(
            id = "bn_tagore_ekla",
            line = "যদি তোর ডাক শুনে কেউ না আসে তবে একলা চলো রে।",
            poet = "রবীন্দ্রনাথ ঠাকুর",
            work = "একলা চলো রে",
            language = "BN",
            startColorHex = 0xFF1A2A4A,
            endColorHex = 0xFF2E4E7E
        ),
        FamousPoetryQuote(
            id = "bn_nazrul_bidrohi",
            line = "বল বীর— বল উন্নত মম শির! শির নেহারি' আমারি নতশির ওই শিখর হিমাদ্রির!",
            poet = "কাজী নজরুল ইসলাম",
            work = "বিদ্রোহী",
            language = "BN",
            startColorHex = 0xFF5C2323,
            endColorHex = 0xFF8C3B2B
        ),
        FamousPoetryQuote(
            id = "bn_jibanananda_banalata",
            line = "পাখির নীড়ের মতো চোখ তুলে নাটোরের বনলতা সেন।",
            poet = "জীবনানন্দ দাশ",
            work = "বনলতা সেন",
            language = "BN",
            startColorHex = 0xFF1F3B36,
            endColorHex = 0xFF2F665B
        ),
        FamousPoetryQuote(
            id = "bn_sukanta_charpatra",
            line = "এ বিশ্বকে এ শিশুর বাসযোগ্য করে যাব আমি— নবজাতকের কাছে এ আমার দৃঢ় অঙ্গীকার।",
            poet = "সুকান্ত ভট্টাচার্য",
            work = "ছাড়পত্র",
            language = "BN",
            startColorHex = 0xFF3A2D4F,
            endColorHex = 0xFF5F4680
        ),
        FamousPoetryQuote(
            id = "bn_chandidas_manush",
            line = "শুনহ মানুষ ভাই, সবার উপরে মানুষ সত্য, তাহার উপরে নাই।",
            poet = "চণ্ডীদাস",
            work = "মানুষ ভজ",
            language = "BN",
            startColorHex = 0xFF4A3728,
            endColorHex = 0xFF7A5638
        ),
        FamousPoetryQuote(
            id = "bn_lalon_ochin",
            line = "খাঁচার ভিতর অচিন পাখি কেমনে আসে যায়।",
            poet = "লালন ফকির",
            work = "অচিন পাখি",
            language = "BN",
            startColorHex = 0xFF22303C,
            endColorHex = 0xFF3E566B
        ),
        FamousPoetryQuote(
            id = "en_tagore_gitanjali",
            line = "Where the mind is without fear and the head is held high.",
            poet = "Rabindranath Tagore",
            work = "Gitanjali",
            language = "EN",
            startColorHex = 0xFF1E324F,
            endColorHex = 0xFF355C8A
        ),
        FamousPoetryQuote(
            id = "en_frost_woods",
            line = "The woods are lovely, dark and deep, but I have promises to keep, and miles to go before I sleep.",
            poet = "Robert Frost",
            work = "Stopping by Woods",
            language = "EN",
            startColorHex = 0xFF1F382E,
            endColorHex = 0xFF345E4C
        ),
        FamousPoetryQuote(
            id = "en_dickinson_hope",
            line = "Hope is the thing with feathers that perches in the soul.",
            poet = "Emily Dickinson",
            work = "Hope",
            language = "EN",
            startColorHex = 0xFF49324B,
            endColorHex = 0xFF734F78
        ),
        FamousPoetryQuote(
            id = "en_wordsworth_daffodils",
            line = "I wandered lonely as a cloud that floats on high o'er vales and hills.",
            poet = "William Wordsworth",
            work = "Daffodils",
            language = "EN",
            startColorHex = 0xFF4E3D1C,
            endColorHex = 0xFF7F632C
        ),
        FamousPoetryQuote(
            id = "en_keats_beauty",
            line = "A thing of beauty is a joy for ever.",
            poet = "John Keats",
            work = "Endymion",
            language = "EN",
            startColorHex = 0xFF53293A,
            endColorHex = 0xFF83425D
        ),
        FamousPoetryQuote(
            id = "en_shelley_winter",
            line = "If Winter comes, can Spring be far behind?",
            poet = "Percy Bysshe Shelley",
            work = "Ode to the West Wind",
            language = "EN",
            startColorHex = 0xFF28354F,
            endColorHex = 0xFF465E8A
        )
    )
}

@Composable
fun PoetryQuotesSection(
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false
) {
    val context = LocalContext.current
    var selectedLang by remember { mutableStateOf("ALL") } // ALL, BN, EN
    var shuffleSeed by remember { mutableIntStateOf(0) }
    var expanded by remember(defaultExpanded) { mutableStateOf(defaultExpanded) }
    var readerIndex by remember { mutableStateOf<Int?>(null) }

    val filteredQuotes = remember(selectedLang, shuffleSeed) {
        val base = when (selectedLang) {
            "BN" -> FamousPoetryQuotes.ALL.filter { it.language == "BN" }
            "EN" -> FamousPoetryQuotes.ALL.filter { it.language == "EN" }
            else -> FamousPoetryQuotes.ALL
        }
        if (shuffleSeed == 0) base else base.shuffled(Random(shuffleSeed))
    }

    val visibleQuotes = if (expanded) filteredQuotes else filteredQuotes.take(4)
    val copiedMsg = stringResource(R.string.poetry_quote_copied)

    val copyQuote: (FamousPoetryQuote) -> Unit = { quote ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = "“${quote.line}” — ${quote.poet} (${quote.work})"
        clipboard.setPrimaryClip(ClipData.newPlainText("Poetry Quote", text))
        Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoStories,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.poetry_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            TextButton(
                onClick = { shuffleSeed = Random.nextInt(1, Int.MAX_VALUE) },
                modifier = Modifier.testTag("poetry_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.reels_shuffle))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("ALL" to "All", "BN" to "বাংলা", "EN" to "Classic").forEach { (key, label) ->
                FilterChip(
                    selected = selectedLang == key,
                    onClick = { selectedLang = key },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.testTag("poetry_lang_$key")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            visibleQuotes.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { quote ->
                        val indexInFiltered = filteredQuotes.indexOf(quote)
                        PoetryQuoteGridCard(
                            quote = quote,
                            onClick = { readerIndex = indexInFiltered.coerceAtLeast(0) },
                            onCopyClick = { copyQuote(quote) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (filteredQuotes.size > 4 && !defaultExpanded) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("poetry_expand_toggle")
                ) {
                    Text(
                        text = if (expanded) stringResource(R.string.poetry_show_less)
                        else stringResource(R.string.poetry_see_all, filteredQuotes.size)
                    )
                }
            }
        }
    }

    val openIdx = readerIndex
    if (openIdx != null && filteredQuotes.isNotEmpty()) {
        val safeIdx = openIdx.coerceIn(0, filteredQuotes.lastIndex)
        val activeQuote = filteredQuotes[safeIdx]
        PoetryQuoteReaderDialog(
            quote = activeQuote,
            currentIndex = safeIdx,
            totalCount = filteredQuotes.size,
            onPrevious = {
                readerIndex = if (safeIdx > 0) safeIdx - 1 else filteredQuotes.lastIndex
            },
            onNext = {
                readerIndex = if (safeIdx < filteredQuotes.lastIndex) safeIdx + 1 else 0
            },
            onCopy = { copyQuote(activeQuote) },
            onDismiss = { readerIndex = null }
        )
    }
}

@Composable
private fun PoetryQuoteGridCard(
    quote: FamousPoetryQuote,
    onClick: () -> Unit,
    onCopyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradient = Brush.linearGradient(
        colors = listOf(Color(quote.startColorHex), Color(quote.endColorHex))
    )

    Box(
        modifier = modifier
            .height(178.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .testTag("poetry_quote_card_${quote.id}")
    ) {
        Icon(
            imageVector = Icons.Outlined.FormatQuote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.22f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(40.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "“${quote.line}”",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (quote.language == "EN") FrauncesFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                    lineHeight = 19.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFFBF5),
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "— ${quote.poet}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE6C4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = quote.work,
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCopyClick,
                    modifier = Modifier.testTag("copy_quote_${quote.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_quote),
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PoetryQuoteReaderDialog(
    quote: FamousPoetryQuote,
    currentIndex: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val gradient = Brush.linearGradient(
            colors = listOf(Color(quote.startColorHex), Color(quote.endColorHex))
        )
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(gradient)
                    .padding(22.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${currentIndex + 1} / $totalCount • ${if (quote.language == "BN") "বাংলা কবিতা" else "Poetry"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }

                    Text(
                        text = "“${quote.line}”",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = if (quote.language == "EN") FrauncesFontFamily else MaterialTheme.typography.headlineSmall.fontFamily,
                            lineHeight = 32.sp
                        ),
                        color = Color(0xFFFFFBF5)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "— ${quote.poet}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE6C4)
                        )
                        Text(
                            text = quote.work,
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                IconButton(onClick = onPrevious) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Previous quote",
                                        tint = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                IconButton(onClick = onNext) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Next quote",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onCopy,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFFFBF5),
                                contentColor = Color(quote.startColorHex)
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("reader_copy_quote")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.poetry_copy_button))
                        }
                    }
                }
            }
        }
    }
}
