package com.example.parent.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.auth.AuthUser
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentUserProfileData
import com.example.parent.model.i18n.parentUiFmt
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.ui.design.AppTopBar
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormField
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ParentUserProfileScreen(
    user: AuthUser?,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = user?.uid?.ifBlank { "local" } ?: "local"
    val initial = remember(uid, user) {
        val stored = ParentSuiteLocalPrefs.loadUserProfile(context, uid)
        stored.copy(displayName = stored.displayName.ifBlank { user?.displayName.orEmpty() })
    }

    var displayName by remember(initial) { mutableStateOf(initial.displayName) }
    var phone by remember(initial) { mutableStateOf(initial.phone) }
    var address by remember(initial) { mutableStateOf(initial.address) }
    var bio by remember(initial) { mutableStateOf(initial.bio) }
    var photoBase64 by remember(initial) { mutableStateOf(initial.photoBase64) }
    var saved by remember { mutableStateOf(false) }

    val draft = ParentUserProfileData(uid, displayName, phone, address, bio, photoBase64)
    val photoBmp = remember(photoBase64) { decodeParentPhoto(photoBase64) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                            val scaled = Bitmap.createScaledBitmap(raw, 256, 256, true)
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        }
                    }.getOrNull()
                }
                if (encoded != null) {
                    photoBase64 = encoded
                    saved = false
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("parent_user_profile_screen")) {
        AppTopBar(
            title = parentUiStr(isHindi, "मेरी प्रोफ़ाइल", "My Profile"),
            subtitle = parentUiStr(isHindi, "फ़ोटो, नाम, फ़ोन और पता", "Photo, name, phone & address"),
            onBackClick = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignTokens.Spacing.screenMargin, vertical = 12.dp)
                .padding(bottom = rememberScrollBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (photoBmp != null) {
                        Image(bitmap = photoBmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(90.dp).clip(CircleShape))
                    } else {
                        Box(Modifier.size(90.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Text(displayName.ifBlank { "P" }.take(2).uppercase(Locale.ROOT), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(text = parentUiStr(isHindi, "फ़ोटो चुनें", "Change Photo"), icon = Icons.Rounded.PhotoCamera, onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                        if (photoBase64.isNotBlank()) {
                            SecondaryButton(text = parentUiStr(isHindi, "हटाएँ", "Remove"), icon = Icons.Rounded.DeleteOutline, onClick = { photoBase64 = ""; saved = false })
                        }
                    }
                    Text(parentUiFmt(isHindi, "पूर्णता: {0}%", "Completeness: {0}%", draft.completenessPercent), style = MaterialTheme.typography.labelMedium)
                    LinearProgressIndicator(progress = { draft.completenessPercent / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
            InfoCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormField(value = displayName, onValueChange = { displayName = it.take(80); saved = false }, label = parentUiStr(isHindi, "पूरा नाम", "Full Name"))
                    FormField(value = phone, onValueChange = { phone = it.take(20); saved = false }, label = parentUiStr(isHindi, "मोबाइल नंबर", "Phone Number"))
                    FormField(value = address, onValueChange = { address = it.take(240); saved = false }, label = parentUiStr(isHindi, "पूरा पता", "Full Address"), singleLine = false)
                    FormField(value = bio, onValueChange = { bio = it.take(160); saved = false }, label = parentUiStr(isHindi, "परिचय / अभिभावक नोट", "About / Guardian Note"), singleLine = false)
                }
            }
            user?.email?.takeIf { it.isNotBlank() }?.let { email ->
                InfoCard {
                    Text(parentUiFmt(isHindi, "खाता ईमेल: {0}", "Account email: {0}", email), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (saved) {
                StatusMessageBox(tone = StatusTone.SUCCESS, message = parentUiStr(isHindi, "प्रोफ़ाइल सुरक्षित सहेजी गई!", "Profile saved on this device!"))
            }
            PrimaryButton(
                text = parentUiStr(isHindi, "प्रोफ़ाइल सहेजें", "Save Profile"),
                icon = Icons.Rounded.Save,
                enabled = displayName.trim().length >= 2,
                onClick = {
                    ParentSuiteLocalPrefs.saveUserProfile(context, uid, draft.copy(updatedAtMs = System.currentTimeMillis()))
                    saved = true
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
