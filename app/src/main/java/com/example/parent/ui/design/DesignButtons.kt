package com.example.parent.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.ui.theme.LocalParentPatternArchSpec
import com.example.parent.ui.theme.LocalParentPatternPalette
import com.example.parent.ui.theme.parentButtonShape

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null,
) {
    val arch = LocalParentPatternArchSpec.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = parentButtonShape(arch),
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.md,
            vertical = DesignTokens.Spacing.sm,
        ),
        modifier = modifier
            .defaultMinSize(minWidth = DesignTokens.Touch.minTarget, minHeight = DesignTokens.Touch.minTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String? = null,
) {
    val arch = LocalParentPatternArchSpec.current
    val palette = LocalParentPatternPalette.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = parentButtonShape(arch),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        border = BorderStroke(
            width = arch.borderWidthDp.dp,
            color = if (enabled) palette.border else palette.border.copy(alpha = 0.5f),
        ),
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.md,
            vertical = DesignTokens.Spacing.sm,
        ),
        modifier = modifier
            .defaultMinSize(minWidth = DesignTokens.Touch.minTarget, minHeight = DesignTokens.Touch.minTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String? = null,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = parentButtonShape(LocalParentPatternArchSpec.current),
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(
            horizontal = DesignTokens.Spacing.sm,
            vertical = DesignTokens.Spacing.xs,
        ),
        modifier = modifier
            .defaultMinSize(minWidth = DesignTokens.Touch.minTarget, minHeight = DesignTokens.Touch.minTarget)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun DestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    filled: Boolean = true,
    testTag: String? = null,
) {
    val shape = parentButtonShape(LocalParentPatternArchSpec.current)
    val base = modifier
        .defaultMinSize(minWidth = DesignTokens.Touch.minTarget, minHeight = DesignTokens.Touch.minTarget)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            contentPadding = PaddingValues(
                horizontal = DesignTokens.Spacing.md,
                vertical = DesignTokens.Spacing.sm,
            ),
            modifier = base,
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
            contentPadding = PaddingValues(
                horizontal = DesignTokens.Spacing.md,
                vertical = DesignTokens.Spacing.sm,
            ),
            modifier = base,
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
