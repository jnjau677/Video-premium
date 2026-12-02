package com.vybe.player.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.MediaRow
import com.vybe.player.ui.library.LibraryViewModel

/**
 * Global search across titles, filenames and folder names. Debounced in the view model by
 * the query flow; the list is the same filtered pipeline the library uses, so results
 * always match what the user sees elsewhere.
 */
@Composable
fun SearchScreen(
    onOpenMedia: (Long, List<Long>) -> Unit,
    onBack: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(state.filter.query) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = LocalVybeColors.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    viewModel.setQuery(it)
                },
                singleLine = true,
                placeholder = { Text("Search titles, files, folders") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; viewModel.setQuery("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = ImeAction.Search,
                ),
                shape = CircleShape,
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
            )
        }

        val queue = state.items.map { it.id }
        when {
            query.isBlank() -> EmptyState(
                title = "Search your library",
                body = "Find videos by title, file name or folder.",
                icon = Icons.Outlined.Search,
            )
            state.items.isEmpty() -> EmptyState(
                title = "No results",
                body = "Nothing matched \"$query\".",
                icon = Icons.Outlined.Search,
            )
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    Text(
                        "${state.items.size} results",
                        style = LocalVybeTypography.current.caption,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                items(state.items, key = { it.id }) { item ->
                    MediaRow(item) { onOpenMedia(item.id, queue) }
                }
            }
        }
    }
}
