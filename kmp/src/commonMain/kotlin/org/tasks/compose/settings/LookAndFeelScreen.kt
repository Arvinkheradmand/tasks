package org.tasks.compose.settings

import org.tasks.themes.TasksIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import org.tasks.themes.BaseTheme
import org.tasks.time.CalendarSystem
import tasks.kmp.generated.resources.Res
import tasks.kmp.generated.resources.color
import tasks.kmp.generated.resources.cancel
import tasks.kmp.generated.resources.calendar_system
import tasks.kmp.generated.resources.calendar_gregorian
import tasks.kmp.generated.resources.calendar_persian
import tasks.kmp.generated.resources.calendar_hijri
import tasks.kmp.generated.resources.language
import tasks.kmp.generated.resources.launcher_icon
import tasks.kmp.generated.resources.markdown
import tasks.kmp.generated.resources.markdown_description
import tasks.kmp.generated.resources.on_launch
import tasks.kmp.generated.resources.open_last_viewed_list
import tasks.kmp.generated.resources.settings_localization
import tasks.kmp.generated.resources.subscription_required
import tasks.kmp.generated.resources.theme
import tasks.kmp.generated.resources.theme_black
import tasks.kmp.generated.resources.theme_dark
import tasks.kmp.generated.resources.theme_day_night
import tasks.kmp.generated.resources.theme_dynamic
import tasks.kmp.generated.resources.theme_light
import tasks.kmp.generated.resources.theme_system_default
import tasks.kmp.generated.resources.theme_wallpaper
import tasks.kmp.generated.resources.translations
import tasks.kmp.generated.resources.widget_open_list
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding

@Composable
fun LookAndFeelScreen(
    themeName: String,
    dynamicColorAvailable: Boolean,
    dynamicColorEnabled: Boolean,
    dynamicColorProOnly: Boolean,
    themeColor: Int,
    launcherColor: Int,
    showLauncherIcon: Boolean = true,
    showLanguage: Boolean = true,
    markdownEnabled: Boolean,
    openLastViewedList: Boolean,
    defaultFilterName: String,
    localeName: String,
    calendarSystem: CalendarSystem = CalendarSystem.GREGORIAN,
    onCalendarSystem: (CalendarSystem) -> Unit = {},
    showCalendarSystem: Boolean = true,
    onTheme: () -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onColor: () -> Unit,
    onLauncher: () -> Unit,
    onMarkdown: (Boolean) -> Unit,
    onOpenLastViewedList: (Boolean) -> Unit,
    onDefaultFilter: () -> Unit,
    onLanguage: () -> Unit,
    onTranslations: () -> Unit,
) {
    var showCalendarPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    ) {
        Spacer(modifier = Modifier.height(SettingsContentPadding))

        Column(
            modifier = Modifier.padding(horizontal = SettingsContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        ) {
            val showColor = !dynamicColorEnabled
            val total = 1 + (if (dynamicColorAvailable) 1 else 0) +
                    (if (showColor) 1 else 0) + (if (showLauncherIcon) 1 else 0)
            var i = 0

            SettingsItemCard(position = CardPosition.forIndex(i++, total)) {
                PreferenceRow(
                    title = stringResource(Res.string.theme),
                    summary = themeName,
                    onClick = onTheme,
                )
            }
            if (dynamicColorAvailable) {
                SettingsItemCard(position = CardPosition.forIndex(i++, total)) {
                    SwitchPreferenceRow(
                        title = stringResource(Res.string.theme_dynamic),
                        checked = dynamicColorEnabled,
                        enabled = !dynamicColorProOnly,
                        onCheckedChange = onDynamicColor,
                        summary = if (dynamicColorProOnly)
                            stringResource(Res.string.subscription_required)
                        else
                            null,
                    )
                }
            }
            if (showColor) {
                SettingsItemCard(position = CardPosition.forIndex(i++, total)) {
                    PreferenceRow(
                        title = stringResource(Res.string.color),
                        leading = { ColorIcon(Color(themeColor)) },
                        onClick = onColor,
                    )
                }
            }
            if (showLauncherIcon) {
                SettingsItemCard(position = CardPosition.forIndex(i, total)) {
                    PreferenceRow(
                        title = stringResource(Res.string.launcher_icon),
                        leading = { ColorIcon(Color(launcherColor)) },
                        onClick = onLauncher,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(SettingsContentPadding))

        SettingsItemCard(modifier = Modifier.padding(horizontal = SettingsContentPadding)) {
            SwitchPreferenceRow(
                title = stringResource(Res.string.markdown),
                summary = stringResource(Res.string.markdown_description),
                checked = markdownEnabled,
                onCheckedChange = onMarkdown,
            )
        }

        SectionHeader(
            stringResource(Res.string.on_launch),
            modifier = Modifier.padding(horizontal = SettingsContentPadding),
        )
        Column(
            modifier = Modifier.padding(horizontal = SettingsContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        ) {
            SettingsItemCard(position = CardPosition.First) {
                SwitchPreferenceRow(
                    title = stringResource(Res.string.open_last_viewed_list),
                    checked = openLastViewedList,
                    onCheckedChange = onOpenLastViewedList,
                )
            }
            SettingsItemCard(position = CardPosition.Last) {
                PreferenceRow(
                    title = stringResource(Res.string.widget_open_list),
                    summary = defaultFilterName,
                    enabled = !openLastViewedList,
                    onClick = onDefaultFilter,
                )
            }
        }

        SectionHeader(
            stringResource(Res.string.settings_localization),
            modifier = Modifier.padding(horizontal = SettingsContentPadding),
        )
        Column(
            modifier = Modifier.padding(horizontal = SettingsContentPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsCardGap),
        ) {
            val localizationItems = 1 + (if (showLanguage) 1 else 0) +
                (if (showCalendarSystem) 1 else 0)
            var localizationIndex = 0
            if (showLanguage) {
                SettingsItemCard(
                    position = CardPosition.forIndex(localizationIndex++, localizationItems),
                ) {
                    PreferenceRow(
                        title = stringResource(Res.string.language),
                        summary = localeName,
                        onClick = onLanguage,
                    )
                }
            }
            if (showCalendarSystem) {
                SettingsItemCard(
                    position = CardPosition.forIndex(localizationIndex++, localizationItems),
                ) {
                    PreferenceRow(
                        title = stringResource(Res.string.calendar_system),
                        summary = stringResource(
                            when (calendarSystem) {
                                CalendarSystem.GREGORIAN -> Res.string.calendar_gregorian
                                CalendarSystem.PERSIAN -> Res.string.calendar_persian
                                CalendarSystem.ISLAMIC_CIVIL -> Res.string.calendar_hijri
                            }
                        ),
                        onClick = { showCalendarPicker = true },
                    )
                }
            }
            SettingsItemCard(
                position = CardPosition.forIndex(localizationIndex, localizationItems),
            ) {
                PreferenceRow(
                    title = stringResource(Res.string.translations),
                    icon = TasksIcons.OPEN_IN_NEW,
                    onClick = onTranslations,
                )
            }
        }

        Spacer(modifier = Modifier.height(SettingsContentPadding))
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }

    if (showCalendarPicker) {
        AlertDialog(
            onDismissRequest = { showCalendarPicker = false },
            title = { Text(stringResource(Res.string.calendar_system)) },
            text = {
                Column {
                    listOf(
                        CalendarSystem.GREGORIAN to Res.string.calendar_gregorian,
                        CalendarSystem.PERSIAN to Res.string.calendar_persian,
                        CalendarSystem.ISLAMIC_CIVIL to Res.string.calendar_hijri,
                    ).forEach { (system, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCalendarSystem(system)
                                    showCalendarPicker = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = calendarSystem == system,
                                onClick = {
                                    onCalendarSystem(system)
                                    showCalendarPicker = false
                                },
                            )
                            Text(stringResource(label))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalendarPicker = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ColorIcon(color: Color) {
    Box(
        modifier = Modifier
            .padding(start = SettingsContentPadding)
            .size(SettingsIconSize)
            .clip(CircleShape)
            .background(color)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            )
    )
}

@Composable
fun baseThemeName(index: Int): String = stringResource(
    when (index) {
        BaseTheme.LIGHT -> Res.string.theme_light
        BaseTheme.BLACK -> Res.string.theme_black
        BaseTheme.DARK -> Res.string.theme_dark
        BaseTheme.WALLPAPER -> Res.string.theme_wallpaper
        BaseTheme.DAY_NIGHT -> Res.string.theme_day_night
        else -> Res.string.theme_system_default
    }
)
