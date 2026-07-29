package com.smartledger.app.ui.settings

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartledger.app.ui.theme.CompactTopBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用内统一相册：按时间汇总设备中可访问的图片，并展示日期与来源。
 *
 * @author liujunjie
 */
@Composable
fun PhotoGalleryScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var permissionRevision by remember { mutableIntStateOf(0) }
    var hasPermission by remember {
        mutableStateOf(context.hasReadableImagesPermission())
    }
    var hasPartialAccess by remember { mutableStateOf(context.hasPartialImagesPermission()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionRevision++
        hasPermission = context.hasReadableImagesPermission()
        hasPartialAccess = context.hasPartialImagesPermission()
    }
    var photos by remember { mutableStateOf<List<GalleryPhoto>?>(null) }
    var importingPhotoId by remember { mutableStateOf<Long?>(null) }
    var selectionError by remember { mutableStateOf("") }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionRevision++
        hasPermission = context.hasReadableImagesPermission()
        hasPartialAccess = context.hasPartialImagesPermission()
    }

    LaunchedEffect(hasPermission, permissionRevision) {
        photos = if (hasPermission) withContext(Dispatchers.IO) { context.queryGalleryPhotos() } else null
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = "选择背景图",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (hasPartialAccess) {
                        TextButton(
                            onClick = { permissionLauncher.launch(requiredImagePermissions()) }
                        ) { Text("选择更多") }
                    }
                }
            )
        }
    ) { padding ->
        when {
            !hasPermission -> GalleryPermissionState(
                modifier = Modifier.padding(padding),
                onRequestPermission = { permissionLauncher.launch(requiredImagePermissions()) },
                onOpenSettings = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            )

            photos == null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            photos!!.isEmpty() -> GalleryEmptyState(Modifier.padding(padding))

            else -> Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (selectionError.isNotBlank()) {
                    Text(
                        text = selectionError,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(photos!!, key = { it.id }) { photo ->
                        GalleryPhotoTile(
                            photo = photo,
                            importing = importingPhotoId == photo.id,
                            enabled = importingPhotoId == null,
                            onClick = {
                                importingPhotoId = photo.id
                                selectionError = ""
                                viewModel.importBackgroundImage(photo.uri) { succeeded ->
                                    if (succeeded) {
                                        onBack()
                                    } else {
                                        importingPhotoId = null
                                        selectionError = "这张图片读取失败，请重新选择"
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** A MediaStore image shown in the unified in-app gallery. @author liujunjie */
private data class GalleryPhoto(
    val id: Long,
    val uri: Uri,
    val capturedAtMillis: Long,
    val source: String,
    val displayName: String
)

@Composable
private fun GalleryPhotoTile(
    photo: GalleryPhoto,
    importing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver
                    .loadThumbnail(photo.uri, Size(360, 360), null)
                    .asImageBitmap()
            }.getOrNull()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            thumbnail?.let {
                Image(
                    bitmap = it,
                    contentDescription = photo.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } ?: CircularProgressIndicator(modifier = Modifier.padding(28.dp))
            if (importing) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }
        Text(
            text = photo.source,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = remember(photo.capturedAtMillis) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    .format(Date(photo.capturedAtMillis))
            },
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun GalleryPermissionState(
    modifier: Modifier,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Collections, contentDescription = null)
        Text("允许访问照片", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        Text(
            "用于在应用内统一展示相机、截图、下载和其他图片；我们只会复制你最终选中的那一张。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp)
        )
        Button(onClick = onRequestPermission) { Text("继续选择") }
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.padding(top = 8.dp)
        ) { Text("打开权限设置") }
    }
}

@Composable
private fun GalleryEmptyState(modifier: Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("没有找到可访问的图片", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Context.hasReadableImagesPermission(): Boolean = when {
    Build.VERSION.SDK_INT >= 34 -> {
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
    }

    Build.VERSION.SDK_INT >= 33 -> ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.READ_MEDIA_IMAGES
    ) == PackageManager.PERMISSION_GRANTED

    else -> ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.READ_EXTERNAL_STORAGE
    ) == PackageManager.PERMISSION_GRANTED
}

/** True when Android 14+ grants only the user-selected photo subset. @author liujunjie */
private fun Context.hasPartialImagesPermission(): Boolean =
    Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        ) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_MEDIA_IMAGES
        ) != PackageManager.PERMISSION_GRANTED

private fun requiredImagePermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )

    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun Context.queryGalleryPhotos(): List<GalleryPhoto> {
    val columns = buildList {
        add(MediaStore.Images.Media._ID)
        add(MediaStore.Images.Media.DISPLAY_NAME)
        add(MediaStore.Images.Media.DATE_TAKEN)
        add(MediaStore.Images.Media.DATE_ADDED)
        add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        add(MediaStore.Images.Media.RELATIVE_PATH)
    }.toTypedArray()
    val result = mutableListOf<GalleryPhoto>()
    contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        columns,
        null,
        null,
        "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"
    )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
        val takenColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
        val addedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
        val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            val taken = cursor.getLong(takenColumn)
            val added = cursor.getLong(addedColumn) * 1_000L
            val bucket = cursor.getString(bucketColumn).orEmpty()
            val path = cursor.getString(pathColumn).orEmpty()
            result += GalleryPhoto(
                id = id,
                uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id),
                capturedAtMillis = taken.takeIf { it > 0L } ?: added,
                source = friendlyImageSource(bucket, path),
                displayName = cursor.getString(nameColumn).orEmpty()
            )
        }
    }
    return result
}

private fun friendlyImageSource(bucket: String, relativePath: String): String {
    val combined = "$relativePath/$bucket".lowercase(Locale.ROOT)
    return when {
        "screenshot" in combined || "截屏" in combined || "截图" in combined -> "屏幕截图"
        "camera" in combined || "相机" in combined -> "相机"
        "download" in combined || "下载" in combined -> "下载内容"
        bucket.isNotBlank() -> bucket
        else -> "其他图片"
    }
}
