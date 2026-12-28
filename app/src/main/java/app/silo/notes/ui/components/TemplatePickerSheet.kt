package app.silo.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.siloPressableScale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatePickerSheet(
    onSelectTemplate: (NoteTemplateId) -> Unit,
    onImportMarkdown: () -> Unit,
    onDismiss: () -> Unit
) {
    val tick = rememberSiloHaptics()
    val items = listOf(
        Triple(NoteTemplateId.BLANK, R.string.template_blank, Icons.Outlined.Description),
        Triple(NoteTemplateId.MEETING, R.string.template_meeting, Icons.Outlined.Groups),
        Triple(NoteTemplateId.JOURNAL, R.string.template_journal, Icons.Outlined.WbSunny),
        Triple(NoteTemplateId.PROJECT, R.string.template_project, Icons.Outlined.RocketLaunch),
        Triple(NoteTemplateId.STUDY, R.string.template_study, Icons.AutoMirrored.Outlined.MenuBook),
        Triple(NoteTemplateId.CHECKLIST, R.string.template_checklist, Icons.Outlined.CheckBox)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        contentColor = SiloTheme.colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = SiloTheme.colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.templates_sheet_title),
                    style = SiloTheme.typography.heading3
                )
            }

            // 2-column compact template grid
            items.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                ) {
                    rowItems.forEach { (id, labelRes, icon) ->
                        TemplateCard(
                            label = stringResource(labelRes),
                            icon = icon,
                            onClick = {
                                tick()
                                onSelectTemplate(id)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = SiloTheme.colors.borderSubtle)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .siloPressableScale()
                    .clip(SiloTheme.radius.md)
                    .clickable {
                        tick()
                        onDismiss()
                        onImportMarkdown()
                    },
                shape = SiloTheme.radius.md,
                color = SiloTheme.colors.surface2,
                border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(SiloTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileUpload,
                        contentDescription = null,
                        tint = SiloTheme.colors.accent,
                        modifier = Modifier.size(SiloTheme.iconSizes.md)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.import_markdown_title),
                            style = SiloTheme.typography.bodyLarge,
                            color = SiloTheme.colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.import_markdown_subtitle),
                            style = SiloTheme.typography.caption,
                            color = SiloTheme.colors.textSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(SiloTheme.spacing.sm))
        }
    }
}

@Composable
private fun TemplateCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .siloPressableScale()
            .clip(SiloTheme.radius.md)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.md,
        color = SiloTheme.colors.surface2,
        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SiloTheme.spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = SiloTheme.radius.sm,
                color = SiloTheme.colors.accentContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SiloTheme.colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                style = SiloTheme.typography.labelMedium,
                color = SiloTheme.colors.textPrimary,
                maxLines = 2
            )
        }
    }
}
