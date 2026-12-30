package com.inventsolutions.audiobox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inventsolutions.audiobox.core.theme.Emerald
import com.inventsolutions.audiobox.core.theme.Surface
import com.inventsolutions.audiobox.core.theme.SurfaceElevated
import com.inventsolutions.audiobox.core.theme.TextSecondary

@Composable
fun AudioBoxApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Library" to Icons.Rounded.LibraryMusic,
        "Albums" to Icons.Rounded.Album,
        "Favorites" to Icons.Rounded.FavoriteBorder,
        "Search" to Icons.Rounded.Search
    )

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Black,
        bottomBar = {
            NavigationBar(containerColor = Surface) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.second, contentDescription = tab.first) },
                        label = { Text(tab.first) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black)
                .padding(padding)
                .padding(horizontal = 22.dp, vertical = 24.dp)
        ) {
            Text(
                text = "AUDIOBOX",
                color = Emerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = when (selectedTab) {
                    1 -> "Your albums"
                    2 -> "Your favorites"
                    3 -> "Find your music"
                    else -> "Your sound."
                },
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "All your music, in one place.",
                color = TextSecondary,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Emerald.copy(alpha = 0.28f),
                                SurfaceElevated,
                                Surface
                            )
                        )
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        "YOUR MUSIC. YOUR RULES.",
                        color = Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Press play.\nLeave the world behind.",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 23.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recently played", color = androidx.compose.ui.graphics.Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("SEE ALL", color = Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Surface)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = Emerald,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Your library is waiting", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text("Scan your device to find offline music.", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}
