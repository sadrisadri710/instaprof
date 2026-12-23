package com.profins.feature.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.core.designsystem.component.BrandMark
import com.profins.core.designsystem.component.ProfinsPrimaryButton
import com.profins.core.designsystem.component.ProfinsSecondaryButton
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.model.AuthError
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginProvider
import kotlinx.coroutines.launch

private data class OnboardingPage(val icon: ImageVector, @StringRes val title: Int, @StringRes val body: Int)

private val pages = listOf(
    OnboardingPage(Icons.Rounded.PhotoLibrary, R.string.onboarding_page1_title, R.string.onboarding_page1_body),
    OnboardingPage(Icons.Rounded.Block, R.string.onboarding_page2_title, R.string.onboarding_page2_body),
    OnboardingPage(Icons.Rounded.Lock, R.string.onboarding_page3_title, R.string.onboarding_page3_body),
)

@Composable
fun OnboardingEntry(viewModel: OnboardingViewModel = hiltViewModel()) {
    val progress by viewModel.loginProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val browserMissing = stringResource(R.string.onboarding_browser_missing)

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is OnboardingEvent.OpenLogin -> openLoginPage(context, event.url, browserMissing)
            }
        }
    }

    OnboardingScreen(
        progress = progress,
        onConnect = viewModel::onConnectClick,
        onSkip = viewModel::onSkipClick,
        instagramAvailable = viewModel.instagramAvailable,
        onDismissError = viewModel::onErrorDismissed,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    progress: LoginProgress,
    onConnect: (LoginProvider) -> Unit,
    onSkip: () -> Unit,
    onDismissError: () -> Unit,
    instagramAvailable: Boolean = true,
) {
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex
    val loading = progress is LoginProgress.InProgress

    // Surface, metinlere tema rengini (onBackground) verir; yoksa koyu temada başlıklar siyah kalır.
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 40.dp)
                TextButton(onClick = onSkip, modifier = Modifier.testTag("skip")) { Text(stringResource(R.string.onboarding_skip)) }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                PageContent(pages[index])
            }

            PagerDots(count = pages.size, current = pagerState.currentPage)
            Spacer(Modifier.height(Spacing.xl))

            if (isLastPage) {
                ProfinsPrimaryButton(
                    text = if (loading) stringResource(R.string.onboarding_connecting) else stringResource(R.string.onboarding_connect),
                    onClick = { onConnect(LoginProvider.FACEBOOK) },
                    loading = loading,
                    modifier = Modifier.fillMaxWidth().testTag("connect"),
                )
                if (instagramAvailable) {
                    Spacer(Modifier.height(Spacing.sm))
                    ProfinsSecondaryButton(
                        text = stringResource(R.string.onboarding_connect_instagram),
                        onClick = { if (!loading) onConnect(LoginProvider.INSTAGRAM) },
                        modifier = Modifier.fillMaxWidth().testTag("connect_instagram"),
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    stringResource(if (instagramAvailable) R.string.onboarding_requirement else R.string.onboarding_requirement_facebook),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                ProfinsSecondaryButton(
                    text = stringResource(R.string.onboarding_next),
                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                    modifier = Modifier.fillMaxWidth().testTag("next"),
                )
            }
        }

        if (progress is LoginProgress.Failed) {
            AuthErrorDialog(progress.error, onDismissError)
        }
    }
}

@Composable
private fun PageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.sm),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(112.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(page.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
        Text(stringResource(page.title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(Spacing.md))
        Text(
            stringResource(page.body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PagerDots(count: Int, current: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "dotWidth")
            val color by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                label = "dotColor",
            )
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .height(8.dp)
                    .width(width)
                    .background(color, CircleShape),
            )
        }
    }
}

@Composable
fun AuthErrorDialog(error: AuthError, onDismiss: () -> Unit) {
    val isNoPro = error is AuthError.NoProfessionalAccount
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.onboarding_error_dismiss)) } },
        title = {
            Text(stringResource(if (isNoPro) R.string.auth_error_no_pro_title else R.string.onboarding_error_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(error.messageRes()))
                // Hata ayrıntısı (ör. "HTTP 502"): kullanıcı ekran görüntüsüyle bildirebilsin diye gösterilir.
                if (error is AuthError.Unknown && !error.message.isNullOrBlank()) {
                    Text(
                        stringResource(R.string.auth_error_detail, error.message.orEmpty().take(200)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("authErrorDetail"),
                    )
                }
                AnimatedVisibility(isNoPro) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(R.string.auth_error_no_pro_step1))
                        Text(stringResource(R.string.auth_error_no_pro_step2))
                        Text(stringResource(R.string.auth_error_no_pro_step3))
                    }
                }
            }
        },
        modifier = Modifier.testTag("authError"),
    )
}

@StringRes
internal fun AuthError.messageRes(): Int = when (this) {
    AuthError.NotConfigured -> R.string.auth_error_not_configured
    AuthError.Cancelled -> R.string.auth_error_cancelled
    AuthError.StateMismatch -> R.string.auth_error_state
    AuthError.InvalidCode -> R.string.auth_error_invalid_code
    AuthError.NoProfessionalAccount -> R.string.auth_error_no_pro_body
    AuthError.Network -> R.string.auth_error_network
    is AuthError.Unknown -> R.string.auth_error_unknown
}

/** Resmi Meta giriş sayfasını Custom Tabs ile açar; şifre uygulamaya hiç girmez. */
fun openLoginPage(context: Context, url: String, browserMissingMessage: String) {
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, browserMissingMessage, Toast.LENGTH_LONG).show()
    }
}
