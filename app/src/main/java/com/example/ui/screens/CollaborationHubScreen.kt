package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CollabStatus
import com.example.data.Collaboration
import com.example.data.EncodedEvidence
import com.example.data.EvidenceFileHelper
import com.example.data.EvidenceType
import com.example.data.ProofSubmission
import com.example.data.ReviewStatus
import com.example.data.SharePermission
import com.example.data.SharedTask
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatDueDate
import com.example.ui.components.shareTextViaChooser
import com.example.ui.theme.StatusCompletedColor
import com.example.ui.theme.StatusInProgressColor
import com.example.ui.theme.StatusOverdueColor
import com.example.ui.theme.StatusReviewColor

@Composable
fun CollaborationHubScreen(
    currentUserId: String,
    mySharedTasksState: UiState<List<SharedTask>>,
    collaborationsState: UiState<List<Collaboration>>,
    submissions: List<ProofSubmission>,
    onLookupShareCode: (String) -> Unit,
    onUpdateShareSettings: (String, Boolean, SharePermission) -> Unit,
    onInviteCollaborator: (Collaboration, String) -> Unit,
    onUpdateCollabProgress: (Collaboration, Long) -> Unit,
    onAddCollabComment: (Collaboration, String) -> Unit,
    onSubmitProof: (Collaboration, String, EvidenceType, String, String, String, Long, () -> Unit) -> Unit,
    onReviewSubmission: (ProofSubmission, ReviewStatus, String, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeCollabForDetail by remember { mutableStateOf<Collaboration?>(null) }
    var collabForProofUpload by remember { mutableStateOf<Collaboration?>(null) }
    var submissionForReview by remember { mutableStateOf<ProofSubmission?>(null) }

    // Keep open collaboration detail synced with real-time Firestore listener
    val liveCollabs = (collaborationsState as? UiState.Success)?.data.orEmpty()
    val syncedActiveCollab = activeCollabForDetail?.let { open ->
        liveCollabs.firstOrNull { it.id == open.id } ?: open
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Shared Links") },
                modifier = Modifier.testTag("hub_tab_shared")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Collaborate (${liveCollabs.size})") },
                modifier = Modifier.testTag("hub_tab_collab")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Proofs (${submissions.size})") },
                modifier = Modifier.testTag("hub_tab_proofs")
            )
        }

        when (selectedTab) {
            0 -> SharedLinksTab(
                mySharedTasksState = mySharedTasksState,
                onLookupShareCode = onLookupShareCode,
                onUpdateShareSettings = onUpdateShareSettings,
                onShowMessage = onShowMessage
            )
            1 -> CollaborationsTab(
                currentUserId = currentUserId,
                collaborationsState = collaborationsState,
                onOpenCollab = { activeCollabForDetail = it },
                onSubmitProofClick = { collabForProofUpload = it }
            )
            2 -> ProofSubmissionsTab(
                currentUserId = currentUserId,
                submissions = submissions,
                onOpenReview = { submissionForReview = it },
                onShowMessage = onShowMessage
            )
        }
    }

    if (syncedActiveCollab != null) {
        CollaborationDetailSheet(
            collab = syncedActiveCollab,
            currentUserId = currentUserId,
            onDismiss = { activeCollabForDetail = null },
            onInvite = { uid -> onInviteCollaborator(syncedActiveCollab, uid) },
            onUpdateProgress = { pct -> onUpdateCollabProgress(syncedActiveCollab, pct) },
            onAddComment = { text -> onAddCollabComment(syncedActiveCollab, text) },
            onOpenSubmitProof = {
                activeCollabForDetail = null
                collabForProofUpload = syncedActiveCollab
            }
        )
    }

    if (collabForProofUpload != null) {
        SubmitProofDialog(
            collab = collabForProofUpload!!,
            onDismiss = { collabForProofUpload = null },
            onSubmit = { note, type, fileName, mime, data, size ->
                onSubmitProof(collabForProofUpload!!, note, type, fileName, mime, data, size) {
                    collabForProofUpload = null
                    selectedTab = 2
                }
            },
            onError = onShowMessage
        )
    }

    if (submissionForReview != null) {
        ReviewSubmissionDialog(
            submission = submissionForReview!!,
            onDismiss = { submissionForReview = null },
            onDecision = { decision, feedback ->
                onReviewSubmission(submissionForReview!!, decision, feedback) {
                    submissionForReview = null
                }
            }
        )
    }
}

@Composable
private fun SharedLinksTab(
    mySharedTasksState: UiState<List<SharedTask>>,
    onLookupShareCode: (String) -> Unit,
    onUpdateShareSettings: (String, Boolean, SharePermission) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var shareLinkInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Open Shared Link Card (Shared With Me)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Open Shared Task Link", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Paste a FocusFlow share URL or code shared by a classmate or teammate to preview and add an independent copy to your private To-Dos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = shareLinkInput,
                        onValueChange = { shareLinkInput = it },
                        placeholder = { Text("focusflow://share/ABC123... or code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_share_link_input")
                    )
                    Button(
                        onClick = { onLookupShareCode(shareLinkInput) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lookup_share_link_button")
                    ) {
                        Text("Preview Shared Task")
                    }
                }
            }
        }

        item {
            Text("My Shared Task Links", style = MaterialTheme.typography.titleLarge)
        }

        when (mySharedTasksState) {
            is UiState.Loading -> items(2) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Rounded.Link, "Could not load shared links", mySharedTasksState.message)
            }
            is UiState.Success -> {
                if (mySharedTasksState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Share,
                            title = "No shared task links yet",
                            subtitle = "Tap the Share icon on any task in My Tasks or Dashboard to generate a secure public share link."
                        )
                    }
                } else {
                    items(mySharedTasksState.data, key = { it.id }) { shared ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(shared.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "Code: ${shared.id} • ${shared.copyCount} copies • ${shared.parsedPermission.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Switch(
                                        checked = shared.active,
                                        onCheckedChange = { nextActive ->
                                            onUpdateShareSettings(shared.id, nextActive, shared.parsedPermission)
                                        }
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SharePermission.entries.forEach { perm ->
                                        FilterChip(
                                            selected = shared.parsedPermission == perm,
                                            onClick = { onUpdateShareSettings(shared.id, shared.active, perm) },
                                            label = { Text(perm.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            copyToClipboard(context, "FocusFlow Share Link", shared.shareLink)
                                            onShowMessage("Share link copied!")
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy Link")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            shareTextViaChooser(
                                                context,
                                                "FocusFlow Task: ${shared.title}",
                                                "Check out my task \"${shared.title}\" on FocusFlow:\n${shared.shareLink}"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Send")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun CollaborationsTab(
    currentUserId: String,
    collaborationsState: UiState<List<Collaboration>>,
    onOpenCollab: (Collaboration) -> Unit,
    onSubmitProofClick: (Collaboration) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (collaborationsState) {
            is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                EmptyStateCard(Icons.Rounded.Groups, "Could not load collaborations", collaborationsState.message)
            }
            is UiState.Success -> {
                if (collaborationsState.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "No collaborative workspaces yet",
                            subtitle = "Tap the Collaborate icon on any task to invite teammates, track live progress, comment, and review completion proof."
                        )
                    }
                } else {
                    items(collaborationsState.data, key = { it.id }) { collab ->
                        val isOwner = collab.ownerId == currentUserId
                        val statusTint = when (collab.parsedStatus) {
                            CollabStatus.APPROVED -> StatusCompletedColor
                            CollabStatus.SUBMITTED_FOR_REVIEW -> StatusReviewColor
                            CollabStatus.CHANGES_REQUESTED -> StatusOverdueColor
                            CollabStatus.ACTIVE -> StatusInProgressColor
                        }
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCollab(collab) }
                                .testTag("collab_card_${collab.id}")
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = statusTint.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = collab.parsedStatus.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusTint,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isOwner) "Owner" else "Collaborator • by ${collab.ownerName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(collab.title, style = MaterialTheme.typography.titleMedium)

                                if (collab.description.isNotBlank()) {
                                    Text(
                                        collab.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "${collab.memberUids.size} member${if (collab.memberUids.size == 1) "" else "s"} • ${collab.parsedComments.size} comments",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${collab.progressPercent}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { (collab.progressPercent.toFloat() / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onOpenCollab(collab) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Open Workspace")
                                    }
                                    if (collab.parsedStatus != CollabStatus.APPROVED) {
                                        Button(
                                            onClick = { onSubmitProofClick(collab) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("submit_proof_btn_${collab.id}")
                                        ) {
                                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Submit Proof")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun ProofSubmissionsTab(
    currentUserId: String,
    submissions: List<ProofSubmission>,
    onOpenReview: (ProofSubmission) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showOnlyPending by remember { mutableStateOf(false) }
    val displayed = remember(submissions, showOnlyPending) {
        if (showOnlyPending) submissions.filter { it.parsedReviewStatus == ReviewStatus.SUBMITTED } else submissions
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showOnlyPending,
                    onClick = { showOnlyPending = false },
                    label = { Text("All Submissions (${submissions.size})") }
                )
                FilterChip(
                    selected = showOnlyPending,
                    onClick = { showOnlyPending = true },
                    label = { Text("Awaiting Review") }
                )
            }
        }

        if (displayed.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Verified,
                    title = "No proof submissions yet",
                    subtitle = "Submit screenshots, PDFs, or reference links inside any Collaborative Workspace for real-time owner approval."
                )
            }
        } else {
            items(displayed, key = { it.id }) { sub ->
                val isOwner = sub.ownerId == currentUserId
                val statusTint = when (sub.parsedReviewStatus) {
                    ReviewStatus.APPROVED -> StatusCompletedColor
                    ReviewStatus.SUBMITTED -> StatusReviewColor
                    ReviewStatus.REJECTED, ReviewStatus.RESUBMISSION_REQUESTED -> StatusOverdueColor
                }
                val previewBitmap = remember(sub.id, sub.evidenceData) {
                    if (sub.parsedEvidenceType == EvidenceType.IMAGE) {
                        EvidenceFileHelper.decodeBase64ToImageBitmap(sub.evidenceData)
                    } else null
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusTint.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = sub.parsedReviewStatus.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusTint,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "By ${sub.submitterName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(sub.taskTitle, style = MaterialTheme.typography.titleMedium)

                        if (sub.note.isNotBlank()) {
                            Text(sub.note, style = MaterialTheme.typography.bodySmall)
                        }

                        // Inline screenshot preview when evidence is an uploaded image
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Submitted proof screenshot: ${sub.fileName}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (sub.parsedEvidenceType) {
                                        EvidenceType.IMAGE -> Icons.Rounded.Image
                                        EvidenceType.DOCUMENT -> Icons.Rounded.AttachFile
                                        EvidenceType.LINK -> Icons.Rounded.Link
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.fileName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (sub.parsedEvidenceType == EvidenceType.LINK) sub.evidenceData else "${sub.fileSizeBytes / 1024} KB • ${sub.mimeType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = {
                                    EvidenceFileHelper.exportAndShareEvidence(context, sub).onFailure { e ->
                                        onShowMessage(e.localizedMessage ?: "Could not open attachment.")
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Open or download evidence")
                                }
                            }
                        }

                        if (sub.ownerFeedback.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = statusTint.copy(alpha = 0.08f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Owner Feedback", style = MaterialTheme.typography.labelSmall, color = statusTint, fontWeight = FontWeight.Bold)
                                    Text(sub.ownerFeedback, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        // Owner Review CTA (only available if owner and not yet terminally APPROVED)
                        if (isOwner && sub.parsedReviewStatus != ReviewStatus.APPROVED) {
                            Button(
                                onClick = { onOpenReview(sub) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_submission_btn_${sub.id}")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Review Submission (Approve / Feedback)")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(76.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollaborationDetailSheet(
    collab: Collaboration,
    currentUserId: String,
    onDismiss: () -> Unit,
    onInvite: (String) -> Unit,
    onUpdateProgress: (Long) -> Unit,
    onAddComment: (String) -> Unit,
    onOpenSubmitProof: () -> Unit
) {
    val isOwner = collab.ownerId == currentUserId
    var sliderVal by remember(collab.progressPercent) { mutableFloatStateOf(collab.progressPercent.toFloat()) }
    var inviteUid by remember { mutableStateOf("") }
    var commentText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(collab.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Status: ${collab.parsedStatus.label} • Owner: ${collab.ownerName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close workspace")
                }
            }

            if (collab.dueAtMillis > 0L) {
                Text("Deadline: ${formatDueDate(collab.dueAtMillis)}", style = MaterialTheme.typography.bodySmall)
            }
            if (collab.description.isNotBlank()) {
                Text(collab.description, style = MaterialTheme.typography.bodyMedium)
            }

            // Progress Slider (editable unless already APPROVED)
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Collaborative Progress", style = MaterialTheme.typography.titleSmall)
                    Text("${sliderVal.toInt()}%", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { onUpdateProgress(sliderVal.toLong()) },
                    valueRange = 0f..100f,
                    enabled = collab.parsedStatus != CollabStatus.APPROVED || isOwner
                )
            }

            if (collab.parsedStatus != CollabStatus.APPROVED) {
                Button(
                    onClick = onOpenSubmitProof,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Submit Completion Proof")
                }
            }

            // Invite Collaborator (Owner only)
            if (isOwner) {
                Text("Invite Collaborator by FocusFlow User ID", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = inviteUid,
                        onValueChange = { inviteUid = it },
                        placeholder = { Text("Paste teammate's User ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (inviteUid.isNotBlank()) {
                                onInvite(inviteUid)
                                inviteUid = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Invite")
                    }
                }
            }

            // Real-Time Comments Thread
            Text("Live Comments (${collab.parsedComments.size})", style = MaterialTheme.typography.titleSmall)
            if (collab.parsedComments.isEmpty()) {
                Text(
                    "No comments yet. Share updates or questions with collaborators.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                collab.parsedComments.forEach { cmt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(cmt.authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(cmt.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 500) commentText = it },
                    placeholder = { Text("Add a comment...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            onAddComment(commentText)
                            commentText = ""
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = "Send comment", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SubmitProofDialog(
    collab: Collaboration,
    onDismiss: () -> Unit,
    onSubmit: (note: String, type: EvidenceType, fileName: String, mime: String, data: String, size: Long) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    var note by remember { mutableStateOf("") }
    var encoded by remember { mutableStateOf<EncodedEvidence?>(null) }
    var linkUrl by remember { mutableStateOf("") }
    var useLinkMode by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            EvidenceFileHelper.encodeImageUri(context, uri)
                .onSuccess { encoded = it; useLinkMode = false }
                .onFailure { onError(it.localizedMessage ?: "Failed to read screenshot.") }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            EvidenceFileHelper.encodeDocumentUri(context, uri)
                .onSuccess { encoded = it; useLinkMode = false }
                .onFailure { onError(it.localizedMessage ?: "Failed to read document.") }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Completion Proof") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(collab.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Screenshot")
                    }
                    OutlinedButton(
                        onClick = {
                            docPicker.launch(arrayOf("application/pdf", "text/*", "application/*"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF / Doc")
                    }
                }

                FilterChip(
                    selected = useLinkMode,
                    onClick = { useLinkMode = !useLinkMode },
                    label = { Text("Or submit cloud link (Drive / GitHub / Docs)") }
                )

                if (useLinkMode) {
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("Evidence URL *") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (encoded != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Ready to upload:", style = MaterialTheme.typography.labelSmall)
                            Text("${encoded!!.fileName} (${encoded!!.sizeBytes / 1024} KB)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 1000) note = it },
                    label = { Text("Completion summary / notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (useLinkMode) {
                        val url = linkUrl.trim()
                        if (url.isNotBlank()) {
                            onSubmit(note, EvidenceType.LINK, "Submitted Link", "text/uri-list", url, 0L)
                        }
                    } else if (encoded != null) {
                        val ev = encoded!!
                        onSubmit(note, ev.evidenceType, ev.fileName, ev.mimeType, ev.base64Data, ev.sizeBytes)
                    }
                },
                enabled = (useLinkMode && linkUrl.isNotBlank()) || (!useLinkMode && encoded != null),
                modifier = Modifier.testTag("confirm_submit_proof_button")
            ) {
                Text("Submit for Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReviewSubmissionDialog(
    submission: ProofSubmission,
    onDismiss: () -> Unit,
    onDecision: (ReviewStatus, String) -> Unit
) {
    var feedback by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review Proof Submission") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(submission.taskTitle, style = MaterialTheme.typography.titleSmall)
                Text("Submitted by ${submission.submitterName} • ${submission.fileName}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { if (it.length <= 1000) feedback = it },
                    label = { Text("Feedback for collaborator") },
                    placeholder = { Text("Great work, or list changes needed...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onDecision(ReviewStatus.APPROVED, feedback) },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCompletedColor),
                    modifier = Modifier.fillMaxWidth().testTag("approve_submission_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Approve Submission")
                }
                OutlinedButton(
                    onClick = { onDecision(ReviewStatus.RESUBMISSION_REQUESTED, feedback) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Request Resubmission")
                }
                OutlinedButton(
                    onClick = { onDecision(ReviewStatus.REJECTED, feedback) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reject with Feedback")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Cancel")
                }
            }
        }
    )
}
