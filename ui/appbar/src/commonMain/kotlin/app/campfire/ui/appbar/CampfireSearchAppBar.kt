// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.appbar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarScrollBehavior
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import app.campfire.common.compose.LocalWindowChromeInsets
import app.campfire.common.compose.SystemSideInsets
import app.campfire.common.compose.extensions.plus
import app.campfire.common.compose.glass.rememberGlassSurface
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.ArrowBack
import app.campfire.common.compose.icons.rounded.Close
import app.campfire.common.compose.icons.rounded.Search
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.common.compose.widgets.UpdateIndicator
import app.campfire.search.api.ui.SearchComponent
import app.campfire.ui.theming.api.widgets.ThemeIconContent
import campfire.ui.appbar.generated.resources.Res
import campfire.ui.appbar.generated.resources.action_back
import campfire.ui.appbar.generated.resources.action_clear_search
import campfire.ui.appbar.generated.resources.search_placeholder_text
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CampfireSearchAppBar(
  searchComponent: SearchComponent,
  themeIconContent: ThemeIconContent,
  themeIconEnabled: Boolean,
  onNavigationClick: () -> Unit,
  modifier: Modifier = Modifier,
  librarySwitcher: LibrarySwitcherModel? = null,
  themeIconBadged: Boolean = false,
  actions: @Composable (RowScope.() -> Unit)? = null,
  scrollBehavior: SearchBarScrollBehavior? = null,
) {
  CampfireSearchAppBar(
    searchComponent = searchComponent,
    navigationIcon = if (themeIconEnabled) {
      {
        // Bare, the icon gets lost over whatever scrolls behind it
        val glassHeight = searchFieldHeight()
        val glass = rememberGlassSurface(
          shape = RoundedCornerShape(glassHeight / 2),
          tint = MaterialTheme.colorScheme.surfaceContainerHigh,
          outlined = false,
        )
        Box(
          contentAlignment = Alignment.Center,
          // As tall as the search field's glass beside it
          modifier = if (glass != null) glass.size(glassHeight) else Modifier,
        ) {
          themeIconContent.Content(
            onClick = onNavigationClick,
            modifier = Modifier
              .size(40.dp)
              .padding(4.dp),
          )
          // Bottom corner, clear of the theme icon's connection dot up top
          AnimatedVisibility(
            visible = themeIconBadged,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd),
          ) {
            UpdateIndicator()
          }
        }
      }
    } else {
      null
    },
    collapsedTrailingIcon = librarySwitcher?.let { model ->
      { LibrarySwitcher(model) }
    },
    actions = actions,
    modifier = modifier,
    scrollBehavior = scrollBehavior,
  )
}

/**
 * The root appbar for top-level screens to re-use to provide a consistent UI experience across
 * their surfaces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampfireSearchAppBar(
  searchComponent: SearchComponent,
  modifier: Modifier = Modifier,
  navigationIcon: (@Composable () -> Unit)? = null,
  collapsedTrailingIcon: (@Composable () -> Unit)? = null,
  actions: @Composable (RowScope.() -> Unit)? = null,
  scrollBehavior: SearchBarScrollBehavior? = null,
) {
  val scope = rememberCoroutineScope()
  val textFieldState = rememberTextFieldState()
  val searchBarState = rememberSearchBarState()
  val inputField =
    @Composable {
      SearchBarDefaults.InputField(
        modifier = Modifier.fillMaxWidth(),
        searchBarState = searchBarState,
        textFieldState = textFieldState,
        onSearch = { scope.launch { searchBarState.animateToCollapsed() } },
        placeholder = {
          Text(
            modifier = Modifier.clearAndSetSemantics {},
            text = stringResource(Res.string.search_placeholder_text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        leadingIcon = {
          AnimatedContent(
            targetState = searchBarState.currentValue,
            contentAlignment = Alignment.Center,
          ) { state ->
            when (state) {
              SearchBarValue.Expanded -> {
                val backLabel = stringResource(Res.string.action_back)
                IconButtonTooltip(text = backLabel) {
                  IconButton(
                    onClick = { scope.launch { searchBarState.animateToCollapsed() } },
                  ) {
                    Icon(
                      CampfireIcons.Rounded.ArrowBack,
                      contentDescription = backLabel,
                    )
                  }
                }
              }
              SearchBarValue.Collapsed -> {
                Icon(CampfireIcons.Rounded.Search, contentDescription = null)
              }
            }
          }
        },
        trailingIcon = {
          AnimatedContent(
            targetState = searchBarState.currentValue,
            contentAlignment = Alignment.Center,
          ) { state ->
            when (state) {
              SearchBarValue.Expanded -> {
                val clearLabel = stringResource(Res.string.action_clear_search)
                IconButtonTooltip(text = clearLabel) {
                  IconButton(
                    onClick = {
                      textFieldState.clearText()
                      scope.launch { searchBarState.animateToCollapsed() }
                    },
                  ) {
                    Icon(CampfireIcons.Rounded.Close, contentDescription = clearLabel)
                  }
                }
              }
              SearchBarValue.Collapsed -> collapsedTrailingIcon?.invoke()
            }
          }
        },
      )
    }

  val glass = rememberGlassSurface(
    shape = RoundedCornerShape(searchFieldHeight() / 2),
    tint = MaterialTheme.colorScheme.surfaceContainerHigh,
  )

  AppBarWithSearch(
    state = searchBarState,
    inputField = if (glass != null) {
      { Box(Modifier.padding(GlassOutlineWidth).then(glass)) { inputField() } }
    } else {
      inputField
    },
    // The bar clips to its shape, and the glass draws its outline just outside its own
    shape = if (glass != null) RectangleShape else SearchBarDefaults.inputFieldShape,
    colors = if (glass != null) {
      SearchBarDefaults.appBarWithSearchColors(
        searchBarColors = SearchBarDefaults.colors(containerColor = Color.Transparent),
        scrolledSearchBarContainerColor = Color.Transparent,
        appBarContainerColor = Color.Transparent,
        scrolledAppBarContainerColor = Color.Transparent,
      )
    } else {
      SearchBarDefaults.appBarWithSearchColors()
    },
    modifier = modifier,
    navigationIcon = navigationIcon,
    actions = actions,
    scrollBehavior = scrollBehavior,
    windowInsets = WindowInsets(),
    contentPadding = SearchBarDefaults.windowInsets
      .add(LocalWindowChromeInsets.current)
      .only(WindowInsetsSides.Top)
      .add(SystemSideInsets)
      .asPaddingValues() + PaddingValues(horizontal = 8.dp),
  )

  // FIXME: HACK to workaround issue where the search bar steals focus from other input fields
  //  See: https://issuetracker.google.com/u/1/issues/457791152

  val density = LocalDensity.current
  val ime = WindowInsets.ime
  val isImeVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
  var addSearchDialogToComposition by remember { mutableStateOf(false) }

  LaunchedEffect(searchBarState.currentValue, isImeVisible) {
    if (searchBarState.currentValue == SearchBarValue.Expanded) {
      addSearchDialogToComposition = true
    } else if (searchBarState.currentValue == SearchBarValue.Collapsed && !isImeVisible) {
      addSearchDialogToComposition = false
    }
  }

  if (addSearchDialogToComposition) {
    ExpandedFullScreenSearchBar(
      state = searchBarState,
      inputField = inputField,
    ) {
      searchComponent.ResultContent(
        textFieldState = textFieldState,
      )
    }
  }
}

/** How tall the search field measures, which grows with the system's text size. */
@Composable
internal fun searchFieldHeight(): Dp {
  val textHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
  return max(SearchBarDefaults.InputFieldHeight, textHeight + InputFieldPadding * 2)
}

/** What the search field puts above and below its text. */
private val InputFieldPadding = 16.dp
internal val GlassOutlineWidth = 1.dp
