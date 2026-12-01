package app.sparebirds.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparebirds.core.Fmt
import app.sparebirds.core.categoryOf
import app.sparebirds.data.CommunityPost
import app.sparebirds.design.SlotCategory
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.Avatar
import app.sparebirds.ui.components.Board
import app.sparebirds.ui.components.BoardScale
import app.sparebirds.ui.components.EmptyState
import app.sparebirds.ui.components.Muted
import app.sparebirds.ui.components.Segmented
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.SlotChip
import app.sparebirds.ui.components.SlotTextField
import app.sparebirds.ui.components.card
import app.sparebirds.ui.theme.SlotIcons

/** Post kinds with the mockup's tinted pills (`.k-story` etc.); dots reuse the category colours. */
enum class PostKind(val db: String, val label: String, val plural: String, val bg: Color, val fg: Color, val dot: Color) {
    STORY("story", "Story", "Stories", Color(0xFFFDE8E6), Color(0xFFA61F18), SlotCategory.EVENTS.fill),
    TIP("tip", "Tip", "Tips", Color(0xFFE2F3E9), Color(0xFF0F6A3B), SlotCategory.TUITION.fill),
    SHOUTOUT("shoutout", "Shout-out", "Shout-outs", Color(0xFFFFF1D0), Color(0xFF7A4D00), SlotCategory.PROMO.fill),
    QUESTION("question", "Question", "Questions", Color(0xFFE5ECFB), Color(0xFF1F46A8), SlotCategory.REMOTE.fill);

    companion object { fun of(db: String) = entries.firstOrNull { it.db == db } ?: STORY }
}

@Composable
fun CommunityRoute(onOpenSlot: (String) -> Unit, vm: CommunityViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    CommunityScreen(state, vm::setKind, vm::openCompose, vm::toggleLike, vm::bookLinked, vm::openThread, onOpenSlot, vm::load)
    state.compose?.let { ComposeSheet(it, vm::updateCompose, vm::submit, vm::closeCompose) }
    state.thread?.let { ThreadSheet(it, vm::updateDraft, vm::sendReply, vm::closeThread) }
}

@Composable
fun CommunityScreen(
    state: CommunityUiState,
    onKind: (String?) -> Unit,
    onWrite: () -> Unit,
    onLike: (CommunityPost) -> Unit,
    onBook: (CommunityPost) -> Unit,
    onOpen: (CommunityPost) -> Unit,
    onOpenSlot: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(C.ground).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Community", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 22.sp)
            SlotButton("Write", onWrite, small = true, icon = SlotIcons.plus)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SlotChip("Everything", state.kind == null, { onKind(null) }, height = 32.dp)
            PostKind.entries.forEach { k -> SlotChip(k.plural, state.kind == k.db, { onKind(k.db) }, dot = k.dot, height = 32.dp) }
        }
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.board) }
            state.notConfigured -> Box(Modifier.padding(20.dp)) { EmptyState("Backend not configured", "Community needs the Supabase project. See docs/setup.md.", icon = SlotIcons.alert) }
            state.error != null -> Box(Modifier.padding(20.dp)) { EmptyState("Couldn't load posts", state.error, icon = SlotIcons.alert, action = "Try again" to onRetry) }
            state.posts.isEmpty() -> Box(Modifier.padding(20.dp)) { EmptyState("Be the first to post", "Share a story, a tip, a shout-out or a question.", icon = SlotIcons.chat, action = "Write" to onWrite) }
            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                item { Spacer(Modifier.height(8.dp)) }
                items(state.posts, key = { it.id }) { p -> PostCard(p, state.me, state.isBusiness, onLike, onBook, onOpen, onOpenSlot) }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun KindPill(kind: PostKind) {
    Text(
        kind.label.uppercase(),
        Modifier.background(kind.bg, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        color = kind.fg, fontSize = 12.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.04.em,
    )
}

@Composable
private fun PostCard(
    p: CommunityPost,
    me: String?,
    isBusiness: Boolean,
    onLike: (CommunityPost) -> Unit,
    onBook: (CommunityPost) -> Unit,
    onOpen: (CommunityPost) -> Unit,
    onOpenSlot: (String) -> Unit,
) {
    val author = p.author
    val kind = PostKind.of(p.kind)
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).card(16.dp, 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(author?.displayName ?: "?", p.authorId, square = author?.isBusiness == true, size = 30.dp)
            Column(Modifier.weight(1f)) {
                Text(author?.displayName ?: "Member", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 18.sp)
                val sub = listOfNotNull(if (author?.isBusiness == true) "Business" else null, author?.homeArea ?: p.areaText ?: p.city).joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, color = C.ink3, fontSize = 12.5.sp)
            }
            KindPill(kind)
        }
        Text(p.title, Modifier.padding(top = 10.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp)
        p.body?.takeIf { it.isNotBlank() }?.let { Text(it, color = C.ink2, fontSize = 14.5.sp, lineHeight = 21.sp, maxLines = 4, overflow = TextOverflow.Ellipsis) }
        p.linked?.let { s ->
            val shape = RoundedCornerShape(10.dp)
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).border(1.dp, C.line, shape).clip(shape)
                    .clickable(role = Role.Button, onClickLabel = "Open linked slot") { onOpenSlot(s.id) }.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Board(Fmt.boardSmall(s.startsAt, s.endsAt), categoryOf(s.category), scale = BoardScale.Sm)
                Column(Modifier.weight(1f)) {
                    Text("${s.title} · ${Fmt.money(s.payPerPerson)}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (s.status == "full") "Full · waitlist open" else "${s.seats} ${if (s.seats == 1) "spot" else "spots"}", color = C.ink3, fontSize = 12.5.sp)
                }
                if (!isBusiness && p.authorId != me && s.status in setOf("open", "full")) SlotButton(if (s.bookingMode == "approve") "Apply" else "Book", { onBook(p) }, small = true)
            }
        }
        val liked = me != null && p.likes.any { it.userId == me }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FootAction(SlotIcons.heart, "${p.likes.size}", if (liked) "Unlike, ${p.likes.size} likes" else "Like, ${p.likes.size} likes", if (liked) C.bad else C.ink3) { onLike(p) }
            FootAction(SlotIcons.reply, if (p.replies.size == 1) "1 reply" else "${p.replies.size} replies", "Replies, ${p.replies.size}", C.ink3) { onOpen(p) }
        }
    }
}

@Composable
private fun FootAction(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, description: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint)
        Text(text, color = C.ink3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ComposeSheet(c: Compose, onUpdate: ((Compose) -> Compose) -> Unit, onSubmit: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = C.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Write to the community", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Segmented(PostKind.entries.map { it.label }, PostKind.entries.indexOf(PostKind.of(c.kind)), { i -> onUpdate { it.copy(kind = PostKind.entries[i].db) } }, Modifier.fillMaxWidth(), groupLabel = "Kind of post")
            SlotTextField(c.title, { v -> onUpdate { it.copy(title = v.take(160)) } }, label = "Headline", placeholder = "e.g. 6 people saved our Saturday reception")
            SlotTextField(c.body, { v -> onUpdate { it.copy(body = v.take(4000)) } }, label = "Say more (optional)", singleLine = false, minHeight = 100.dp)
            if (c.mySlots.isNotEmpty()) {
                Text("Link one of your slots", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SlotChip("None", c.linkedSlotId == null, { onUpdate { it.copy(linkedSlotId = null) } })
                    c.mySlots.forEach { s -> SlotChip("${Fmt.boardSmall(s.startsAt, s.endsAt)} · ${s.title.take(18)}", c.linkedSlotId == s.id, { onUpdate { it.copy(linkedSlotId = s.id) } }, dot = categoryOf(s.category).fill) }
                }
            }
            c.error?.let { Text(it, color = C.bad, fontSize = 14.sp) }
            SlotButton("Post", onSubmit, Modifier.fillMaxWidth(), loading = c.posting)
        }
    }
}

@Composable
private fun ThreadSheet(t: Thread, onDraft: (String) -> Unit, onSend: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = C.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KindPill(PostKind.of(t.post.kind))
            Text(t.post.title, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp)
            t.post.body?.let { Text(it, color = C.ink2, fontSize = 14.5.sp, lineHeight = 21.sp) }
            when {
                t.replies == null -> CircularProgressIndicator(Modifier.size(24.dp), color = C.board)
                t.replies.isEmpty() -> Muted("No replies yet.", size = 14f)
                else -> t.replies.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(r.author?.displayName ?: "?", r.author?.id, square = r.author?.isBusiness == true, size = 28.dp)
                        Column(Modifier.weight(1f)) {
                            Text(r.author?.displayName ?: "Member", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(r.body, color = C.ink2, fontSize = 14.5.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SlotTextField(t.draft, onDraft, Modifier.weight(1f), placeholder = "Write a reply", singleLine = false)
                SlotButton("Send", onSend, enabled = t.draft.isNotBlank(), loading = t.sending)
            }
        }
    }
}
