package com.utube.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.utube.tv.R

val FredokaFont = FontFamily(
    Font(R.font.fredoka_bold, weight = FontWeight.Normal),
    Font(R.font.fredoka_bold, weight = FontWeight.SemiBold),
    Font(R.font.fredoka_bold, weight = FontWeight.Bold)
)

val NunitoFont = FontFamily(
    Font(R.font.nunito_bold, weight = FontWeight.Normal),
    Font(R.font.nunito_bold, weight = FontWeight.Medium),
    Font(R.font.nunito_bold, weight = FontWeight.SemiBold),
    Font(R.font.nunito_bold, weight = FontWeight.Bold)
)

/**
 * Playful Enchanted-Forest inspired KuttiPetti mark & wordmark.
 * KuttiPetti (Malayalam: കുട്ടിപ്പെട്ടി) means "Little Box" / TV for Kids.
 */
@Composable
fun UTubeBrandLogo(
    iconSize: Dp = 44.dp,
    fontSize: TextUnit = 26.sp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.kuttipetti_logo),
            contentDescription = "KuttiPetti",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * 0.28f))
                .border(1.5.dp, Color(0xFFFDE68A).copy(alpha = 0.8f), RoundedCornerShape(iconSize * 0.28f))
        )

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFFDE047), fontWeight = FontWeight.Bold)) {
                    append("Kutti")
                }
                withStyle(SpanStyle(color = Color(0xFFFFFBEB), fontWeight = FontWeight.Bold)) {
                    append("Petti")
                }
            },
            style = TextStyle(
                fontFamily = FredokaFont,
                fontSize = fontSize,
                letterSpacing = 0.5.sp,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 3f),
                    blurRadius = 8f
                )
            )
        )
    }
}
