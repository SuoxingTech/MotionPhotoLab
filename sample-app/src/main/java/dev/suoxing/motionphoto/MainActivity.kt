package dev.suoxing.motionphoto

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.suoxing.motionphoto.ui.theme.MotionPhotoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 34) {
            window.setColorMode(ActivityInfo.COLOR_MODE_HDR)
        }
        enableEdgeToEdge()
        setContent {
            MotionPhotoTheme {
                MotionPhotoDemo()
            }
        }
    }
}

private enum class DemoTab(
    val title: String,
    val description: String,
) {
    CREATE(
        title = "Create",
        description = "Build a Motion Photo from one still image and one video, then verify and export it.",
    ),
    INSPECT(
        title = "Inspect",
        description = "Open an existing Motion Photo and preview the extracted still image, video, gain map, and metadata.",
    ),
}

private enum class StatusTone {
    Idle,
    Ready,
    Working,
    Success,
    Error,
}

private data class DemoUiState(
    val selectedUri: Uri? = null,
    val isLoading: Boolean = false,
    val parseResult: MotionPhotoParseResult? = null,
    val errorMessage: String? = null,
)

private data class ComposeUiState(
    val imageUri: Uri? = null,
    val videoUri: Uri? = null,
    val isWorking: Boolean = false,
    val workingLabel: String? = null,
    val composeResult: MotionPhotoComposeResult? = null,
    val savedUri: Uri? = null,
    val errorMessage: String? = null,
)

@Composable
private fun MotionPhotoDemo() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inspectState by remember { mutableStateOf(DemoUiState()) }
    var composeState by remember { mutableStateOf(ComposeUiState()) }
    var selectedTabName by rememberSaveable { mutableStateOf(DemoTab.CREATE.name) }
    val selectedTab = DemoTab.valueOf(selectedTabName)

    val inspectPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }

        inspectState = DemoUiState(selectedUri = uri, isLoading = true)
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    MotionPhotoParser.parse(context, uri)
                }
            }
            inspectState = result.fold(
                onSuccess = {
                    DemoUiState(
                        selectedUri = uri,
                        parseResult = it,
                    )
                },
                onFailure = {
                    DemoUiState(
                        selectedUri = uri,
                        errorMessage = it.message ?: "Failed to parse the selected file.",
                    )
                },
            )
        }
    }

    val composeImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            composeState = composeState.copy(
                imageUri = uri,
                composeResult = null,
                savedUri = null,
                errorMessage = null,
            )
        }
    }

    val composeVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            composeState = composeState.copy(
                videoUri = uri,
                composeResult = null,
                savedUri = null,
                errorMessage = null,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.18f),
                    ),
                ),
            ),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                HeroCard()
                DemoTabCard(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTabName = it.name },
                )

                when (selectedTab) {
                    DemoTab.CREATE -> {
                        ComposeFlowSection(
                            composeState = composeState,
                            onPickImage = {
                                composeImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onClearImage = {
                                composeState = composeState.copy(
                                    imageUri = null,
                                    composeResult = null,
                                    savedUri = null,
                                    errorMessage = null,
                                )
                            },
                            onPickVideo = {
                                composeVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                )
                            },
                            onClearVideo = {
                                composeState = composeState.copy(
                                    videoUri = null,
                                    composeResult = null,
                                    savedUri = null,
                                    errorMessage = null,
                                )
                            },
                            onCompose = {
                                val imageUri = composeState.imageUri ?: return@ComposeFlowSection
                                val videoUri = composeState.videoUri ?: return@ComposeFlowSection
                                composeState = composeState.copy(
                                    isWorking = true,
                                    workingLabel = "Generating Motion Photo package...",
                                    composeResult = null,
                                    savedUri = null,
                                    errorMessage = null,
                                )
                                scope.launch {
                                    val result = runCatching {
                                        MotionPhotoComposer.compose(context, imageUri, videoUri)
                                    }
                                    composeState = result.fold(
                                        onSuccess = {
                                            composeState.copy(
                                                isWorking = false,
                                                workingLabel = null,
                                                composeResult = it,
                                                errorMessage = null,
                                            )
                                        },
                                        onFailure = {
                                            composeState.copy(
                                                isWorking = false,
                                                workingLabel = null,
                                                composeResult = null,
                                                errorMessage = it.message ?: "Failed to generate Motion Photo.",
                                            )
                                        },
                                    )
                                }
                            },
                            onSave = {
                                val composeResult = composeState.composeResult ?: return@ComposeFlowSection
                                composeState = composeState.copy(
                                    isWorking = true,
                                    workingLabel = "Saving the generated file to DCIM/Camera...",
                                    errorMessage = null,
                                )
                                scope.launch {
                                    val saveResult = runCatching {
                                        withContext(Dispatchers.IO) {
                                            MotionPhotoComposer.saveToGallery(context, composeResult)
                                        }
                                    }
                                    composeState = saveResult.fold(
                                        onSuccess = {
                                            composeState.copy(
                                                isWorking = false,
                                                workingLabel = null,
                                                savedUri = it,
                                            )
                                        },
                                        onFailure = {
                                            composeState.copy(
                                                isWorking = false,
                                                workingLabel = null,
                                                errorMessage = it.message ?: "Failed to save the file.",
                                            )
                                        },
                                    )
                                }
                            },
                            onReset = {
                                composeState = ComposeUiState()
                            },
                        )
                    }

                    DemoTab.INSPECT -> {
                        InspectFlowSection(
                            uiState = inspectState,
                            onPickMotionPhoto = {
                                inspectPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onReset = {
                                inspectState = DemoUiState()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .padding(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                StatusPill(
                    text = "Demo toolkit",
                    tone = StatusTone.Success,
                    modifier = Modifier.wrapContentWidth(),
                )
                Text(
                    text = "Motion Photo Toolkit",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "This demo now separates the two core workflows: creating a new Motion Photo and inspecting an existing one. Pick a path, follow the steps, and open technical details only when you need them.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeaturePill("Create from image + video")
                    FeaturePill("Preview extracted still image, video, and optional gain map")
                    FeaturePill("Expand metadata and raw XMP only when needed")
                }
            }
        }
    }
}

@Composable
private fun DemoTabCard(
    selectedTab: DemoTab,
    onTabSelected: (DemoTab) -> Unit,
) {
    InfoCard(
        title = "Choose a workflow",
        subtitle = selectedTab.description,
    ) {
        TabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = Color.Transparent,
            divider = {},
        ) {
            DemoTab.entries.forEach { tab ->
                Tab(
                    selected = tab == selectedTab,
                    onClick = { onTabSelected(tab) },
                    text = {
                        Text(
                            text = tab.title,
                            fontWeight = if (tab == selectedTab) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ComposeFlowSection(
    composeState: ComposeUiState,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onCompose: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
) {
    val imageName by rememberAssetDisplayName(composeState.imageUri)
    val videoName by rememberAssetDisplayName(composeState.videoUri)
    val readyCount = listOf(composeState.imageUri, composeState.videoUri).count { it != null }
    val isReadyToCompose = composeState.imageUri != null && composeState.videoUri != null
    var showTechnicalDetails by rememberSaveable(composeState.composeResult?.motionPhotoFile?.absolutePath) {
        mutableStateOf(false)
    }

    FlowStepCard(
        stepLabel = "Step 1",
        title = "Choose the source files",
        description = "Pick one still image and one short video. The app will keep JPEG input intact when possible, and it can re-encode HEIC or AVIF to JPEG while preserving gain map data when the platform exposes it.",
        statusLabel = when (readyCount) {
            2 -> "Ready"
            1 -> "1 of 2 selected"
            else -> "Waiting"
        },
        statusTone = if (isReadyToCompose) StatusTone.Ready else StatusTone.Idle,
    ) {
        AssetSelectionCard(
            title = "Still image",
            supportingText = "Best for a single photo frame. JPEG is reused as-is. HEIC, HEIF, and AVIF will be converted to JPEG for output.",
            selectedLabel = imageName,
            emptyStateText = "No image selected yet.",
            actionText = if (composeState.imageUri == null) "Pick image" else "Change image",
            onPick = onPickImage,
            onClear = if (composeState.imageUri != null && !composeState.isWorking) onClearImage else null,
        ) {
            composeState.imageUri?.let { uri ->
                SelectedImagePreview(uri = uri)
            }
        }

        AssetSelectionCard(
            title = "Short video",
            supportingText = "The embedded video can come from MP4 or MOV. Apple Live Photo MOV input will be remuxed into a Motion Photo-compatible container when needed.",
            selectedLabel = videoName,
            emptyStateText = "No video selected yet.",
            actionText = if (composeState.videoUri == null) "Pick video" else "Change video",
            onPick = onPickVideo,
            onClear = if (composeState.videoUri != null && !composeState.isWorking) onClearVideo else null,
        ) {
            composeState.videoUri?.let { uri ->
                VideoPreview(
                    videoUri = uri,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
    }

    FlowStepCard(
        stepLabel = "Step 2",
        title = "Generate and export",
        description = "When both files are ready, the app builds a Motion Photo, parses it back to verify the result, and can save the final JPEG into DCIM/Camera.",
        statusLabel = when {
            composeState.isWorking -> "Working"
            composeState.savedUri != null -> "Saved"
            composeState.composeResult != null -> "Generated"
            isReadyToCompose -> "Ready"
            else -> "Waiting"
        },
        statusTone = when {
            composeState.errorMessage != null -> StatusTone.Error
            composeState.isWorking -> StatusTone.Working
            composeState.savedUri != null -> StatusTone.Success
            composeState.composeResult != null -> StatusTone.Ready
            isReadyToCompose -> StatusTone.Ready
            else -> StatusTone.Idle
        },
    ) {
        if (composeState.isWorking) {
            WorkingBanner(composeState.workingLabel ?: "Working...")
        }

        composeState.errorMessage?.let { errorMessage ->
            ErrorBanner(
                message = errorMessage,
                supportingText = "If the source image or video uses an unsupported format, the composer can fail before the verification step.",
            )
        }

        composeState.savedUri?.let { savedUri ->
            SuccessBanner(
                message = "Saved to gallery",
                supportingText = savedUri.toString(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalButton(
                modifier = Modifier.weight(1f),
                enabled = isReadyToCompose && !composeState.isWorking,
                onClick = onCompose,
            ) {
                Text(
                    if (composeState.composeResult == null) {
                        "Generate Motion Photo"
                    } else {
                        "Generate again"
                    },
                )
            }

            OutlinedButton(
                modifier = Modifier.weight(1f),
                enabled = !composeState.isWorking,
                onClick = onReset,
            ) {
                Text("Reset")
            }
        }

        if (composeState.composeResult != null) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !composeState.isWorking && composeState.savedUri == null,
                onClick = onSave,
            ) {
                Text(
                    if (composeState.savedUri == null) {
                        "Save to gallery"
                    } else {
                        "Saved to gallery"
                    },
                )
            }
        } else {
            Text(
                text = "The output summary and extracted preview will appear below after a successful generation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    composeState.composeResult?.let { composeResult ->
        ComposeSummaryCard(
            composeResult = composeResult,
            savedUri = composeState.savedUri,
        )
        ParsedImageCard(
            parseResult = composeResult.verificationResult,
            title = "Verified still image",
        )
        composeResult.verificationResult.gainMapFile?.let {
            ParsedGainMapCard(
                parseResult = composeResult.verificationResult,
                title = "Verified gain map",
            )
        }
        ParsedVideoCard(
            parseResult = composeResult.verificationResult,
            title = "Verified embedded video",
        )
        InfoCard(
            title = "Technical verification",
            subtitle = "Open this section to inspect the parsed-back metadata, file offsets, container directory, and final XMP packet written by the composer.",
            trailing = {
                TextButton(onClick = { showTechnicalDetails = !showTechnicalDetails }) {
                    Text(if (showTechnicalDetails) "Hide" else "Show")
                }
            },
        ) {
            if (showTechnicalDetails) {
                composeResult.preparedVideoFile?.let { preparedVideoFile ->
                    KeyValueLine("Prepared video file", preparedVideoFile.absolutePath)
                }
                MetadataCard(
                    parseResult = composeResult.verificationResult,
                    title = "Verification metadata",
                )
                InfoCard(
                    title = "Written XMP",
                    subtitle = "Raw packet generated for the new Motion Photo file.",
                ) {
                    Text(
                        text = composeResult.xmpPacket,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            } else {
                Text(
                    text = "Technical details are hidden to keep the main flow focused on picking files, generating output, and previewing the extracted result.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InspectFlowSection(
    uiState: DemoUiState,
    onPickMotionPhoto: () -> Unit,
    onReset: () -> Unit,
) {
    val selectedName by rememberAssetDisplayName(uiState.selectedUri)
    var showTechnicalDetails by rememberSaveable(uiState.parseResult?.imageFile?.absolutePath) {
        mutableStateOf(false)
    }

    FlowStepCard(
        stepLabel = "Step 1",
        title = "Pick a Motion Photo",
        description = "Choose an existing Motion Photo or animated still from the system picker. The parser reads XMP metadata to locate the primary image, embedded video, and optional gain map.",
        statusLabel = when {
            uiState.isLoading -> "Parsing"
            uiState.parseResult != null -> "Ready"
            uiState.selectedUri != null -> "Selected"
            else -> "Waiting"
        },
        statusTone = when {
            uiState.isLoading -> StatusTone.Working
            uiState.parseResult != null -> StatusTone.Ready
            uiState.selectedUri != null -> StatusTone.Success
            else -> StatusTone.Idle
        },
    ) {
        AssetSelectionCard(
            title = "Motion Photo asset",
            supportingText = "The parser follows Motion Photo and Ultra HDR conventions to split the file into a still image, video, and optional gain map.",
            selectedLabel = selectedName,
            emptyStateText = "No Motion Photo selected yet.",
            actionText = if (uiState.selectedUri == null) "Pick Motion Photo" else "Pick another file",
            onPick = onPickMotionPhoto,
            onClear = if ((uiState.selectedUri != null || uiState.parseResult != null || uiState.errorMessage != null) && !uiState.isLoading) {
                onReset
            } else {
                null
            },
        ) {
            uiState.selectedUri?.let { selectedUri ->
                KeyValueLine("URI", selectedUri.toString())
            }
        }
    }

    FlowStepCard(
        stepLabel = "Step 2",
        title = "Review the extracted content",
        description = "After parsing, the app shows the extracted still image, embedded video, and optional gain map first. Technical metadata stays collapsed until you ask for it.",
        statusLabel = when {
            uiState.isLoading -> "Working"
            uiState.errorMessage != null -> "Failed"
            uiState.parseResult != null -> "Ready"
            else -> "Waiting"
        },
        statusTone = when {
            uiState.errorMessage != null -> StatusTone.Error
            uiState.isLoading -> StatusTone.Working
            uiState.parseResult != null -> StatusTone.Success
            else -> StatusTone.Idle
        },
    ) {
        when {
            uiState.isLoading -> {
                WorkingBanner("Parsing Motion Photo...")
            }

            uiState.errorMessage != null -> {
                ErrorBanner(
                    message = uiState.errorMessage,
                    supportingText = "Make sure the file is actually a Motion Photo or animated still that contains an appended video.",
                )
            }

            uiState.parseResult == null -> {
                Text(
                    text = "Once parsing succeeds, the extracted previews and summary will appear below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    uiState.parseResult?.let { parseResult ->
        ParseSummaryCard(parseResult = parseResult)
        ParsedImageCard(parseResult = parseResult)
        parseResult.gainMapFile?.let {
            ParsedGainMapCard(parseResult = parseResult)
        }
        ParsedVideoCard(parseResult = parseResult)
        InfoCard(
            title = "Technical metadata",
            subtitle = "Open this section to inspect offsets, container items, and the metadata fields used to locate the embedded video.",
            trailing = {
                TextButton(onClick = { showTechnicalDetails = !showTechnicalDetails }) {
                    Text(if (showTechnicalDetails) "Hide" else "Show")
                }
            },
        ) {
            if (showTechnicalDetails) {
                MetadataCard(parseResult = parseResult)
            } else {
                Text(
                    text = "The advanced parser metadata is hidden to keep the inspection flow focused on the extracted visual assets.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ComposeSummaryCard(
    composeResult: MotionPhotoComposeResult,
    savedUri: Uri?,
) {
    val context = LocalContext.current
    InfoCard(
        title = "Output summary",
        subtitle = "The generated file was parsed back immediately, so the preview below reflects what the current writing pipeline produced.",
    ) {
        KeyValueLine("File name", composeResult.displayName)
        KeyValueLine("Output size", context.byteSummary(composeResult.totalBytes))
        KeyValueLine("Image pipeline", composeResult.imageProcessingDescription)
        KeyValueLine("Video pipeline", composeResult.videoProcessingDescription)
        KeyValueLine(
            "Gain map in output",
            if (composeResult.outputImageHasGainMap) {
                "Yes"
            } else {
                "No"
            },
        )
        KeyValueLine(
            "Saved to gallery",
            savedUri?.toString() ?: "Not saved yet",
        )
        KeyValueLine("Output file", composeResult.motionPhotoFile.absolutePath)
    }
}

@Composable
private fun ParseSummaryCard(parseResult: MotionPhotoParseResult) {
    val context = LocalContext.current
    InfoCard(
        title = "Parse summary",
        subtitle = "A quick overview of what the parser extracted before you dive into previews or raw metadata.",
    ) {
        KeyValueLine(
            "Primary image",
            "${parseResult.imageMimeType} • ${context.byteSummary(parseResult.imageBytes)}",
        )
        KeyValueLine(
            "Embedded video",
            "${parseResult.videoMimeType} • ${context.byteSummary(parseResult.videoBytes)}",
        )
        KeyValueLine(
            "Gain map",
            if (parseResult.gainMapFile != null) {
                "${parseResult.gainMapMimeType ?: "unknown"} • ${context.byteSummary(parseResult.gainMapBytes ?: 0)}"
            } else {
                "Not present"
            },
        )
        KeyValueLine("Metadata source", parseResult.metadataSource.label)
        KeyValueLine("Original file size", context.byteSummary(parseResult.sourceBytes))
    }
}

@Composable
private fun FlowStepCard(
    stepLabel: String,
    title: String,
    description: String,
    statusLabel: String,
    statusTone: StatusTone,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(text = statusLabel, tone = statusTone)
            }

            content()
        }
    }
}

@Composable
private fun AssetSelectionCard(
    title: String,
    supportingText: String,
    selectedLabel: String?,
    emptyStateText: String,
    actionText: String,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
    preview: @Composable ColumnScope.() -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    text = if (selectedLabel == null) "Missing" else "Selected",
                    tone = if (selectedLabel == null) StatusTone.Idle else StatusTone.Ready,
                )
            }

            Text(
                text = selectedLabel ?: emptyStateText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selectedLabel != null) FontWeight.Medium else FontWeight.Normal,
                color = if (selectedLabel != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            preview()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onPick,
                ) {
                    Text(actionText)
                }
                if (onClear != null) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onClear,
                    ) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedImagePreview(uri: Uri) {
    val bitmapState by rememberDecodedBitmapFromUri(uri)
    if (bitmapState != null) {
        Image(
            bitmap = bitmapState ?: return,
            contentDescription = "Selected image preview",
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "Preview unavailable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (tone) {
        StatusTone.Idle -> MaterialTheme.colorScheme.surfaceContainerHighest
        StatusTone.Ready -> MaterialTheme.colorScheme.secondaryContainer
        StatusTone.Working -> MaterialTheme.colorScheme.primaryContainer
        StatusTone.Success -> MaterialTheme.colorScheme.tertiaryContainer
        StatusTone.Error -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (tone) {
        StatusTone.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
        StatusTone.Ready -> MaterialTheme.colorScheme.onSecondaryContainer
        StatusTone.Working -> MaterialTheme.colorScheme.onPrimaryContainer
        StatusTone.Success -> MaterialTheme.colorScheme.onTertiaryContainer
        StatusTone.Error -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun FeaturePill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun WorkingBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String?,
    supportingText: String? = null,
) {
    if (message == null) {
        return
    }
    FeedbackBanner(
        message = message,
        supportingText = supportingText,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    )
}

@Composable
private fun SuccessBanner(
    message: String,
    supportingText: String? = null,
) {
    FeedbackBanner(
        message = message,
        supportingText = supportingText,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    )
}

@Composable
private fun FeedbackBanner(
    message: String,
    supportingText: String?,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
            )
            supportingText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.88f),
                )
            }
        }
    }
}

@Composable
private fun ParsedImageCard(
    parseResult: MotionPhotoParseResult,
    title: String = "Extracted still image",
) {
    val context = LocalContext.current
    val bitmapState by rememberDecodedBitmap(parseResult.imageFile)
    InfoCard(
        title = title,
        subtitle = "Preview of the extracted primary image segment.",
    ) {
        bitmapState?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = "Extracted still image",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.FillWidth,
            )
        }
        KeyValueLine("Mime type", parseResult.imageMimeType)
        KeyValueLine("File size", context.byteSummary(parseResult.imageBytes))
        KeyValueLine("Cache file", parseResult.imageFile.absolutePath)
    }
}

@Composable
private fun ParsedGainMapCard(
    parseResult: MotionPhotoParseResult,
    title: String = "Extracted gain map",
) {
    val context = LocalContext.current
    val gainMapFile = parseResult.gainMapFile ?: return
    val bitmapState by rememberDecodedBitmap(gainMapFile)
    InfoCard(
        title = title,
        subtitle = "This preview shows the standalone JPEG gain map, not the final HDR-rendered image.",
    ) {
        bitmapState?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = "Extracted gain map image",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.FillWidth,
            )
        }
        KeyValueLine("Mime type", parseResult.gainMapMimeType ?: "unknown")
        KeyValueLine("File size", context.byteSummary(parseResult.gainMapBytes ?: 0))
        KeyValueLine("Cache file", gainMapFile.absolutePath)
        parseResult.gainMapSummary?.let { gainMapSummary ->
            Text(
                text = "HDRGM metadata",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            KeyValueLine("Version", gainMapSummary.version ?: "null")
            KeyValueLine("BaseRenditionIsHDR", gainMapSummary.baseRenditionIsHDR ?: "null")
            KeyValueLine("GainMapMin", gainMapSummary.gainMapMin ?: "null")
            KeyValueLine("GainMapMax", gainMapSummary.gainMapMax ?: "null")
            KeyValueLine("Gamma", gainMapSummary.gamma ?: "null")
            KeyValueLine("OffsetSDR", gainMapSummary.offsetSdr ?: "null")
            KeyValueLine("OffsetHDR", gainMapSummary.offsetHdr ?: "null")
            KeyValueLine("HDRCapacityMin", gainMapSummary.hdrCapacityMin ?: "null")
            KeyValueLine("HDRCapacityMax", gainMapSummary.hdrCapacityMax ?: "null")
        }
    }
}

@Composable
private fun ParsedVideoCard(
    parseResult: MotionPhotoParseResult,
    title: String = "Extracted embedded video",
) {
    val context = LocalContext.current
    InfoCard(
        title = title,
        subtitle = "Preview of the video segment extracted from the Motion Photo container.",
    ) {
        VideoPreview(
            videoUri = remember(parseResult.videoFile) { Uri.fromFile(parseResult.videoFile) },
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        KeyValueLine("Mime type", parseResult.videoMimeType)
        KeyValueLine("File size", context.byteSummary(parseResult.videoBytes))
        KeyValueLine("Cache file", parseResult.videoFile.absolutePath)
    }
}

@Composable
private fun MetadataCard(
    parseResult: MotionPhotoParseResult,
    title: String = "Technical metadata",
) {
    val context = LocalContext.current
    InfoCard(
        title = title,
        subtitle = "Offsets, XMP fields, and container directory entries derived from the selected Motion Photo.",
    ) {
        KeyValueLine("Metadata source", parseResult.metadataSource.label)
        KeyValueLine("Original file size", context.byteSummary(parseResult.sourceBytes))
        KeyValueLine("Primary image end offset", parseResult.imageEndOffset.toString())
        KeyValueLine("Video start offset", parseResult.videoStartOffset.toString())
        KeyValueLine("Gain map start offset", parseResult.gainMapStartOffset?.toString() ?: "null")
        KeyValueLine("MotionPhoto flag", parseResult.xmpSummary.motionPhotoFlag?.toString() ?: "null")
        KeyValueLine("Version", parseResult.xmpSummary.motionPhotoVersion?.toString() ?: "null")
        KeyValueLine(
            "PresentationTimestampUs",
            parseResult.xmpSummary.presentationTimestampUs?.toString() ?: "null",
        )
        KeyValueLine(
            "Legacy MicroVideoOffset",
            parseResult.xmpSummary.microVideoOffset?.toString() ?: "null",
        )
        Text(
            text = "Container items",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        if (parseResult.xmpSummary.items.isEmpty()) {
            Text(
                text = "No Container:Item or GContainer:Item entries were found.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            parseResult.xmpSummary.items.forEachIndexed { index, item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Item ${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        KeyValueLine("Semantic", item.semantic ?: "null")
                        KeyValueLine("Mime type", item.mimeType ?: "null")
                        KeyValueLine("Length", item.length?.toString() ?: "null")
                        KeyValueLine("Padding", item.padding?.toString() ?: "null")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun KeyValueLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun VideoPreview(
    videoUri: Uri,
    modifier: Modifier = Modifier,
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            VideoView(context).apply {
                videoViewRef = this
                setOnPreparedListener { player ->
                    player.isLooping = true
                    start()
                }
            }
        },
        update = { videoView ->
            val target = videoUri.toString()
            if (videoView.tag != target) {
                videoView.tag = target
                videoView.setVideoURI(videoUri)
            }
        },
    )

    DisposableEffect(videoUri) {
        onDispose {
            videoViewRef?.stopPlayback()
        }
    }
}

@Composable
private fun rememberDecodedBitmap(file: File?): State<ImageBitmap?> {
    return produceState<ImageBitmap?>(initialValue = null, key1 = file?.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                file
                    ?.takeIf(File::exists)
                    ?.absolutePath
                    ?.let(BitmapFactory::decodeFile)
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
}

@Composable
private fun rememberDecodedBitmapFromUri(uri: Uri?): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, key1 = uri?.toString()) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val targetUri = uri ?: return@withContext null
                val source = ImageDecoder.createSource(context.contentResolver, targetUri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }.asImageBitmap()
            }.getOrNull()
        }
    }
}

@Composable
private fun rememberAssetDisplayName(uri: Uri?): State<String?> {
    val context = LocalContext.current
    return produceState(initialValue = null, key1 = uri?.toString()) {
        value = withContext(Dispatchers.IO) {
            uri?.let(context::resolveDisplayName)
        }
    }
}

private fun Context.resolveDisplayName(uri: Uri): String {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0 && cursor.moveToFirst()) {
            return cursor.getString(nameIndex)
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
}

private fun Context.byteSummary(bytes: Int): String {
    return "${Formatter.formatShortFileSize(this, bytes.toLong())} ($bytes bytes)"
}

private val MetadataSource.label: String
    get() = when (this) {
        MetadataSource.CONTAINER_DIRECTORY -> "Container directory"
        MetadataSource.LEGACY_MICRO_VIDEO_OFFSET -> "Legacy MicroVideoOffset"
    }
