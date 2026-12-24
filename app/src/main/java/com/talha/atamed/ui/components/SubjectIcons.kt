package com.talha.atamed.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.talha.atamed.R
import com.talha.atamed.domain.SlotType
import com.talha.atamed.domain.SubjectIconMatcher
import com.talha.atamed.domain.SubjectIconType
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens

@DrawableRes
fun subjectIconRes(department: String, slotType: SlotType = SlotType.OTHER): Int =
    when (SubjectIconMatcher.resolve(department, slotType)) {
        SubjectIconType.DNA -> R.drawable.ic_subj_dna
        SubjectIconType.FLASK -> R.drawable.ic_subj_flask
        SubjectIconType.HEART -> R.drawable.ic_subj_heart
        SubjectIconType.BONE -> R.drawable.ic_subj_bone
        SubjectIconType.WAVE -> R.drawable.ic_subj_wave
        SubjectIconType.MICROSCOPE -> R.drawable.ic_subj_microscope
        SubjectIconType.STETHOSCOPE -> R.drawable.ic_subj_stethoscope
        SubjectIconType.CHART -> R.drawable.ic_subj_chart
        SubjectIconType.EXAM -> R.drawable.ic_tab_exams
        SubjectIconType.SUN -> R.drawable.ic_subj_sun
        SubjectIconType.BOOK -> R.drawable.ic_subj_book
    }

@Composable
fun SubjectSquircleNode(
    department: String,
    slotType: SlotType,
    accentColor: Color,
    size: Dp = AtaMedDimens.SquircleNodeSize,
    cornerRadius: Dp = AtaMedDimens.SquircleNodeRadius,
    iconSize: Dp = size / 2,
    modifier: Modifier = Modifier,
) {
    val iconTint = if (AtaMedColors.IsDark) Color(0xFF141416) else Color.White
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accentColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(subjectIconRes(department, slotType)),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}
