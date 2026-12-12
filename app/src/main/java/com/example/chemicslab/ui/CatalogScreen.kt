package com.example.chemicslab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.chemicslab.ui.components.AppTextField
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.data.sampleItems
import com.example.chemicslab.ui.components.AppTextField
import com.example.chemicslab.ui.components.EmptyState
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.components.LightDarkPreviews
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    allItems: List<Experiment>,
    onItemClick: (Int) -> Unit
) {
    // Small UI-only state: saved across rotation
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query, allItems) {
        allItems.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subject.label.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Experiment Catalog") }) }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            AppTextField(
                value = query,
                onValueChange = { query = it },
                label = "Search experiments",
                leadingIcon = Icons.Default.Search,
                modifier = Modifier.padding(AppTheme.spacing.m)
            )
            if (filtered.isEmpty()) {
                EmptyState(
                    message = if (allItems.isEmpty()) {
                        "There are no experiments yet"
                    } else {
                        "No experiments match \"$query\""
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(AppTheme.spacing.m),
                    verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ItemCard(
                            title = item.title,
                            subtitle = item.description,
                            caption = item.subject.label,
                            onClick = { onItemClick(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun CatalogScreenPreview() {
    ChemicsLabTheme {
        CatalogScreen(allItems = sampleItems, onItemClick = {})
    }
}

@LightDarkPreviews
@Composable
private fun CatalogScreenEmptyPreview() {
    ChemicsLabTheme {
        CatalogScreen(allItems = emptyList(), onItemClick = {})
    }
}
