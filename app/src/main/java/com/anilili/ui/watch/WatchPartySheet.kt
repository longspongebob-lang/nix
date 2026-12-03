package com.anilili.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anilili.data.party.WatchPartyManager
import com.anilili.data.party.WatchPartyRole
import com.anilili.ui.components.MidnightHelper
import com.anilili.ui.components.MidnightSectionLabel

private val PARTY_REACTIONS = listOf("🔥", "😂", "😭", "😮", "👏")

/**
 * In-player Watch Party sheet for hosting or joining a synced playback room.
 */
@Composable
internal fun WatchPartySheet(
    onDismiss: () -> Unit,
    fullscreen: Boolean = false,
) {
    val partyState by WatchPartyManager.state.collectAsState()
    var addressInput by remember { mutableStateOf(partyState.joinAddress) }
    var roomCodeInput by remember { mutableStateOf(partyState.roomCode) }

    PlayerOptionsSheet(
        title = "Watch Party",
        paneTitle = "Watch Party synced playback",
        closeDescription = "Close Watch Party",
        onDismiss = onDismiss,
        fullscreen = fullscreen,
    ) {
        if (partyState.role == WatchPartyRole.NONE) {
            MidnightSectionLabel("Host a room")
            MidnightHelper("Friends on the same network or relay can sync play, pause, and seek with you.")
            Button(
                onClick = { WatchPartyManager.startHost() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                Text("Start Hosting Watch Party")
            }

            MidnightSectionLabel("Join a room")
            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                label = { Text("Host address (e.g. ws://192.168.1.10:17945)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = roomCodeInput,
                onValueChange = { roomCodeInput = it },
                label = { Text("Room code (optional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            )
            OutlinedButton(
                onClick = {
                    if (addressInput.isNotBlank()) {
                        WatchPartyManager.join(addressInput, roomCodeInput)
                    }
                },
                enabled = addressInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Join Watch Party")
            }
            if (partyState.statusMessage.isNotBlank()) {
                MidnightHelper(partyState.statusMessage)
            }
        } else {
            MidnightSectionLabel(
                if (partyState.role == WatchPartyRole.HOST) "Hosting Watch Party" else "Joined Watch Party",
            )
            if (partyState.roomCode.isNotBlank()) {
                MidnightHelper("Room code: ${partyState.roomCode}")
            }
            if (partyState.joinAddress.isNotBlank()) {
                MidnightHelper("Address: ${partyState.joinAddress}")
            }
            if (partyState.role == WatchPartyRole.HOST) {
                MidnightHelper("Connected friends: ${partyState.peerCount}")
            } else if (partyState.statusMessage.isNotBlank()) {
                MidnightHelper(partyState.statusMessage)
            }

            MidnightSectionLabel("Live reactions")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                PARTY_REACTIONS.forEach { emoji ->
                    OutlinedButton(
                        onClick = { WatchPartyManager.sendReaction(emoji) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(emoji, fontSize = 18.sp)
                    }
                }
            }

            OutlinedButton(
                onClick = { WatchPartyManager.leave() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text("Leave Watch Party")
            }
        }
    }
}

/**
 * Brief floating reaction pill shown over the video when anyone in the Watch Party reacts.
 */
@Composable
fun WatchPartyReactionOverlay(
    emoji: String?,
    modifier: Modifier = Modifier,
) {
    if (emoji.isNullOrBlank()) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(16.dp)
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = emoji,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
