package com.semo.keyboard.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

object SemoShapes {
    val panel = RectangleShape
    val card = RoundedCornerShape(14.dp)
    val small = RoundedCornerShape(10.dp)
    val pill = RoundedCornerShape(50)
    val circle = CircleShape
}

object SemoSpacing {
    val edge = 8.dp
    val gap = 6.dp
    val fab = 48.dp
    val fabLift = 12.dp
}
