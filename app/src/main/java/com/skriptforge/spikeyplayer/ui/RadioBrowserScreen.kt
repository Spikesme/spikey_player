package com.skriptforge.spikeyplayer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.skriptforge.spikeyplayer.R
import com.skriptforge.spikeyplayer.data.radio.RadioCountry
import com.skriptforge.spikeyplayer.data.radio.RadioTag
import com.skriptforge.spikeyplayer.model.RadioStation

@Composable
fun RadioBrowserScreen(
    stations: List<RadioStation>,
    favorites: Set<RadioStation>,
    countries: List<RadioCountry>,
    tags: List<RadioTag>,
    selectedCountry: String?,
    selectedTag: String?,
    onSearch: (String?, String?, String?) -> Unit,
    onStationClick: (RadioStation) -> Unit,
    onToggleFavorite: (RadioStation) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFavoritesOnly by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search and Filters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { 
                searchQuery = it
                onSearch(it, selectedCountry, selectedTag)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text(stringResource(R.string.search_radio_placeholder), color = Color.Gray) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { 
                        searchQuery = ""
                        onSearch(null, selectedCountry, selectedTag)
                    }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.Gray)
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Gray
            )
        )

        // Country and Tag filters
        LazyRow(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            item {
                FilterChip(
                    selected = showFavoritesOnly,
                    onClick = { showFavoritesOnly = !showFavoritesOnly },
                    label = { Text(stringResource(R.string.tab_favorites)) },
                    leadingIcon = if (showFavoritesOnly) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else null
                )
            }
            item {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    FilterChip(
                        selected = selectedCountry != null,
                        onClick = { expanded = true },
                        label = { Text(selectedCountry ?: stringResource(R.string.all_countries)) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                    )
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.all_countries)) },
                            onClick = {
                                expanded = false
                                onSearch(searchQuery, null, selectedTag)
                            }
                        )
                        countries.forEach { country ->
                            DropdownMenuItem(
                                text = { Text(country.name) },
                                onClick = {
                                    expanded = false
                                    onSearch(searchQuery, country.name, selectedTag)
                                }
                            )
                        }
                    }
                }
            }
            item {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    FilterChip(
                        selected = selectedTag != null,
                        onClick = { expanded = true },
                        label = { Text(selectedTag ?: stringResource(R.string.all_genres)) },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                    )
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.all_genres)) },
                            onClick = {
                                expanded = false
                                onSearch(searchQuery, selectedCountry, null)
                            }
                        )
                        tags.forEach { tag ->
                            DropdownMenuItem(
                                text = { Text(tag.name) },
                                onClick = {
                                    expanded = false
                                    onSearch(searchQuery, selectedCountry, tag.name)
                                }
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (showFavoritesOnly) {
                if (favorites.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.no_radio_favorites), color = Color.Gray)
                        }
                    }
                } else {
                    items(favorites.toList()) { station ->
                        RadioStationItem(
                            station = station,
                            isFavorite = true,
                            onClick = { onStationClick(station) },
                            onToggleFavorite = { onToggleFavorite(station) }
                        )
                    }
                }
            } else {
                // Always show favorites at the top if no search query
                if (searchQuery.isEmpty() && favorites.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.radio_favorites),
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(favorites.toList()) { station ->
                        RadioStationItem(
                            station = station,
                            isFavorite = true,
                            onClick = { onStationClick(station) },
                            onToggleFavorite = { onToggleFavorite(station) }
                        )
                    }
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color.DarkGray)
                    }
                }

                items(stations) { station ->
                    RadioStationItem(
                        station = station,
                        isFavorite = favorites.any { it.uuid == station.uuid },
                        onClick = { onStationClick(station) },
                        onToggleFavorite = { onToggleFavorite(station) }
                    )
                }
            }
        }
    }
}

@Composable
fun RadioStationItem(
    station: RadioStation,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(
                text = station.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = {
            Text(
                text = listOfNotNull(station.country, station.tags)
                    .filter { it.isNotBlank() }
                    .joinToString(" • "),
                color = Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingContent = {
            AsyncImage(
                model = station.favicon?.takeIf { it.isNotBlank() } ?: R.drawable.ic_launcher_foreground, // Fallback icon
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                contentScale = ContentScale.Crop
            )
        },
        trailingContent = {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.Gray
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}
