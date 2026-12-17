package com.kelin.app.feature.ask

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kelin.app.core.session.SessionSnapshotReader
import com.kelin.app.data.ask.AskService
import com.kelin.app.data.v3.V3ClientIdStore
import com.kelin.app.domain.rules.V3SpiritGateRules
import java.util.UUID

internal data class AskTabScope(
    val session: SessionSnapshotReader,
    val service: AskService,
    val clientIds: V3ClientIdStore,
    val accountUserId: UUID,
)

@Composable
internal fun AskHostScreen(
    scope: AskTabScope,
    isOffline: Boolean,
    onSpiritMissing: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSpiritChat: ((UUID, String) -> Unit)? = null,
    onRootChanged: (Boolean) -> Unit = {},
) {
    val hasSpirit = V3SpiritGateRules.hasSpirit(scope.session.snapshot)
    var navigation by remember(scope) { mutableStateOf(AskHostNavigation()) }
    var lastDraft by remember(scope) { mutableStateOf("") }
    var childRefreshTick by remember(scope) { mutableIntStateOf(0) }
    var matchAttempt by remember(scope) { mutableIntStateOf(0) }
    val homeModel = remember(scope) {
        AskHistoryModel(
            session = scope.session,
            askService = scope.service,
            isOffline = isOffline,
        )
    }

    LaunchedEffect(hasSpirit) {
        navigation = navigation.enforceSpiritGate(hasSpirit)
    }

    if (!hasSpirit) {
        LaunchedEffect(Unit) { onRootChanged(true) }
        AskSpiritGateScreen(
            onStartHatch = onSpiritMissing,
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(navigation.isAtRoot) { onRootChanged(navigation.isAtRoot) }

    BackHandler(enabled = !navigation.isAtRoot) {
        navigation = navigation.pop()
        childRefreshTick += 1
    }

    when (val route = navigation.current) {
        null -> AskHomeScreen(
            model = homeModel,
            isOffline = isOffline,
            refreshTick = navigation.homeRefreshTick,
            onComposeQuestion = {
                lastDraft = ""
                navigation = navigation.push(AskRoute.ComposeQuestion, hasSpirit)
            },
            onOpenAllQuestions = {
                navigation = navigation.push(AskRoute.AllQuestions, hasSpirit)
            },
            onOpenDetail = { id ->
                navigation = navigation.push(AskRoute.QuestionDetail(id), hasSpirit)
            },
            onOpenReview = { id ->
                navigation = navigation.push(AskRoute.Review(id), hasSpirit)
            },
            onOpenSpiritProfile = { id, name, official ->
                navigation = navigation.push(AskRoute.SpiritProfile(id, name, official), hasSpirit)
            },
            modifier = modifier,
        )
        AskRoute.ComposeQuestion -> AskQuestionInputScreen(
            initialText = lastDraft,
            isOffline = isOffline,
            onBack = { navigation = navigation.pop() },
            onSubmit = { text ->
                lastDraft = text
                matchAttempt += 1
                navigation = navigation.push(AskRoute.Matching(text, matchAttempt), hasSpirit)
            },
            modifier = modifier,
        )
        is AskRoute.Matching -> AskMatchingScreen(
            scope = scope,
            questionText = route.questionText,
            isOffline = isOffline,
            onMatched = { question ->
                lastDraft = ""
                navigation = navigation.completeMatching(AskRoute.Answer(question), hasSpirit)
            },
            onUnmatched = { text ->
                lastDraft = ""
                navigation = navigation.completeMatching(AskRoute.Unmatched(text), hasSpirit)
            },
            onBackToInput = { navigation = navigation.pop() },
            modifier = modifier,
        )
        is AskRoute.Answer -> AskDialogueScreen(
            title = "问艺作答",
            questionId = route.initialQuestion.id,
            initialQuestion = route.initialQuestion,
            scope = scope,
            isOffline = isOffline,
            refreshTick = childRefreshTick,
            onBack = { navigation = navigation.popToRoot() },
            onOpenReview = { id ->
                navigation = navigation.push(AskRoute.Review(id), hasSpirit)
            },
            onOpenSpiritProfile = { id, name, official ->
                navigation = navigation.push(AskRoute.SpiritProfile(id, name, official), hasSpirit)
            },
            modifier = modifier,
        )
        is AskRoute.Unmatched -> AskUnmatchedScreen(
            questionText = route.questionText,
            onAskAgain = {
                lastDraft = ""
                navigation = navigation.popToRoot().push(AskRoute.ComposeQuestion, hasSpirit)
            },
            onBackHome = { navigation = navigation.popToRoot() },
            modifier = modifier,
        )
        AskRoute.AllQuestions -> AskAllQuestionsScreen(
            scope = scope,
            isOffline = isOffline,
            refreshTick = childRefreshTick,
            onBack = { navigation = navigation.pop() },
            onOpenDetail = { id ->
                navigation = navigation.push(AskRoute.QuestionDetail(id), hasSpirit)
            },
            onOpenReview = { id ->
                navigation = navigation.push(AskRoute.Review(id), hasSpirit)
            },
            onOpenSpiritProfile = { id, name, official ->
                navigation = navigation.push(AskRoute.SpiritProfile(id, name, official), hasSpirit)
            },
            modifier = modifier,
        )
        is AskRoute.QuestionDetail -> AskDialogueScreen(
            title = "问答详情",
            questionId = route.questionId,
            initialQuestion = null,
            scope = scope,
            isOffline = isOffline,
            refreshTick = childRefreshTick,
            onBack = {
                navigation = navigation.pop()
                childRefreshTick += 1
            },
            onOpenReview = { id ->
                navigation = navigation.push(AskRoute.Review(id), hasSpirit)
            },
            onOpenSpiritProfile = { id, name, official ->
                navigation = navigation.push(AskRoute.SpiritProfile(id, name, official), hasSpirit)
            },
            modifier = modifier,
        )
        is AskRoute.Review -> AskReviewScreen(
            questionId = route.questionId,
            scope = scope,
            isOffline = isOffline,
            onBack = {
                navigation = navigation.pop()
                childRefreshTick += 1
            },
            modifier = modifier,
        )
        is AskRoute.SpiritProfile -> AskSpiritProfileScreen(
            spiritId = route.spiritId,
            spiritName = route.spiritName,
            official = route.official,
            scope = scope,
            isOffline = isOffline,
            onBack = { navigation = navigation.pop() },
            onOpenSpiritChat = onOpenSpiritChat,
            modifier = modifier,
        )
    }
}
