package com.example.chemicslab

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.chemicslab.ui.components.AppTextField
import com.example.chemicslab.ui.components.ItemCard
import com.example.chemicslab.ui.components.PrimaryButton
import com.example.chemicslab.ui.components.SecondaryButton
import com.example.chemicslab.ui.components.TextActionButton
import com.example.chemicslab.ui.theme.AppTheme
import com.example.chemicslab.ui.theme.ChemicsLabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(text = stringResource(id = R.string.app_name)) })
        }
    ) { innerPadding ->
        ComponentsShowcase(modifier = Modifier.padding(innerPadding))
    }
}

@Composable
fun ComponentsShowcase(modifier: Modifier = Modifier) {
    var name by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val nameError =
        if (submitted && name.isBlank()) "Поле не може бути порожнім" else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(AppTheme.spacing.m)
    ) {
        Text("Поле вводу", style = MaterialTheme.typography.titleLarge)
        // Замініть підпис і підказку на терміни вашої предметної області
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "Пошук",
            errorText = nameError,
            supportingText = "Введіть назву експерименту",
            leadingIcon = Icons.Default.Search
        )

        Text("Кнопки", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.spacing.s)) {
            PrimaryButton(
                text = "Пошук",
                onClick = { submitted = true },
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Search
            )
            SecondaryButton(
                text = "Скинути",
                onClick = { name = ""; submitted = false },
                modifier = Modifier.weight(1f)
            )
        }
        TextActionButton(text = "Детальніше", onClick = { })
        PrimaryButton(text = "Недоступна дія", onClick = { }, enabled = false)

        Text("Останні експерименти", style = MaterialTheme.typography.titleLarge)
        // Замініть тестові дані на дані вашої предметної області
        ItemCard(
            title = "Закон Ома",
            subtitle = "Сила струму в провіднику прямо пропорційна напрузі на його кінцях і обернено пропорційна електричному опору цієї ділянки",
            caption = "Останнє",
            onClick = { }
        )
        ItemCard(
            title = "Правила Кірхгофа",
            subtitle = "Якщо ділянка кола містить " +
                    "p" +
                    " вузлів, то вона описується " +
                    "p " +
                    "− " +
                    "1 " +
                    " рівняннями струмів. Це може застосувати й до інших фізичних явищ (наприклад, система трубопроводів рідини чи газу з насосами), де виконується закон збереження частинок середовища і потоку цих часток.",
            onClick = { }
        )
        ItemCard(
            title = "Метод еквівалентного генератора",
            subtitle = "метод перетворення електричних кіл, за якого схеми, що складаються з кількох гілок із джерелами ЕРС, зводяться до однієї гілки з еквівалентним значенням.",
            caption = "Тренд",
            onClick = { }
        )
    }
}

@Preview(name = "Світла тема", showBackground = true)
@Preview(
    name = "Темна тема",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MainScreenPreview() {
    ChemicsLabTheme() {
        MainScreen()
    }
}

// MainActivity.kt залишається таким, як у попередній практичній роботі:
// у setContent викликається /* НазваТеми */ { MainScreen() }
