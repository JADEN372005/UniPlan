package com.uniplan.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniplan.app.ui.theme.OnPastel
import com.uniplan.app.util.VietnameseText
import java.time.LocalDate

// ─────────────────────────────────────────────────────────────
//  Bộ component dùng chung theo phong cách Tiimo
// ─────────────────────────────────────────────────────────────

/** Tiêu đề lớn đầu màn hình (thay TopAppBar), tự chừa chỗ cho status bar. */
@Composable
fun TiimoHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        actions()
    }
}

/** Nút icon tròn mềm (nền trắng) dùng trên header. */
@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
        }
    }
}

/** Tiêu đề mục + hành động phụ bên phải. */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

/** Ô vuông bo tròn chứa emoji – "icon hoạt động" đặc trưng của Tiimo. */
@Composable
fun EmojiTile(
    emoji: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    corner: Dp = 16.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(text = emoji, fontSize = (size.value * 0.48f).sp)
    }
}

/** Nút tick tròn mềm, có hiệu ứng khi hoàn thành. */
@Composable
fun SoftCheck(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 30.dp,
    label: String = "Đánh dấu hoàn thành"
) {
    val bg by animateColorAsState(
        targetValue = if (checked) color else Color.Transparent,
        animationSpec = tween(220),
        label = "checkBg"
    )
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(220),
        label = "checkScale"
    )
    Box(
        modifier = modifier
            // Ô tick nhỏ (30dp) nhưng vùng chạm vẫn đủ 48dp theo hướng dẫn trợ năng
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = 2.dp,
                color = if (checked) color else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (scale > 0.01f) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.6f * scale)
            )
        }
    }
}

/** Chip dạng viên thuốc, chọn được. */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: String? = null,
    leadingIcon: ImageVector? = null,
    selectedColor: Color = MaterialTheme.colorScheme.onBackground,
    selectedContentColor: Color = MaterialTheme.colorScheme.background
) {
    val bg by animateColorAsState(
        if (selected) selectedColor else MaterialTheme.colorScheme.surfaceContainerHighest,
        label = "pillBg"
    )
    val fg = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        } else if (leading != null) {
            Text(leading, fontSize = 15.sp, color = fg)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

/** Vòng tiến độ dày, đầu bo tròn – dùng cho đồng hồ & thẻ "đang diễn ra". */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "ring"
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            if (animated > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

/** Thanh tiến độ mềm (bo tròn hoàn toàn). */
@Composable
fun SoftProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 10.dp
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "bar")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/** Dải 2 tuần cuộn ngang để chọn ngày (giống thanh ngày đầu màn hình Tiimo). */
@Composable
fun DayStrip(
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    // Hiển thị từ thứ Hai tuần trước đến Chủ nhật tuần sau
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val start = monday.minusDays(7)
    val days = remember(start) { (0 until 21).map { start.plusDays(it.toLong()) } }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 7)

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(days) { d ->
            val isSel = d == selected
            val isToday = d == today
            val bg by animateColorAsState(
                when {
                    isSel -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                label = "dayBg"
            )
            val fg = if (isSel) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .selectable(selected = isSel, role = Role.Tab, onClick = { onSelect(d) })
                    .clearAndSetSemantics {
                        contentDescription = VietnameseText.fullDate(d) + if (isToday) ", hôm nay" else ""
                        this.selected = isSel
                    }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = VietnameseText.dayShort(d.dayOfWeek.value),
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = d.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                )
            }
        }
    }
}

/** Trạng thái trống thân thiện: emoji lớn + lời nhắn + nút hành động. */
@Composable
fun FriendlyEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
            ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

// ─── Thanh điều hướng dưới dạng viên thuốc nổi ───

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun TiimoBottomBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onSelect: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    centerIcon: ImageVector? = null,
    centerLabel: String = "",
    onCenterClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(32.dp), clip = false)
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                // Nút trung tâm (Trợ lý AI) nằm giữa thanh điều hướng
                if (centerIcon != null && onCenterClick != null && index == items.size / 2) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onBackground)
                            .clickable(onClick = onCenterClick, onClickLabel = centerLabel, role = Role.Button),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(centerIcon, contentDescription = centerLabel, tint = MaterialTheme.colorScheme.background, modifier = Modifier.size(24.dp))
                    }
                }
                val selected = currentRoute == item.route
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    label = "navBg"
                )
                val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item) })
                        .clearAndSetSemantics {
                            contentDescription = item.label
                            this.selected = selected
                        }
                        .padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(22.dp))
                    if (selected && LocalDensity.current.fontScale <= 1.3f) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/** Màu chữ cố định trên ô pastel (để dùng ở các màn khác). */
val PastelContent: Color get() = OnPastel
