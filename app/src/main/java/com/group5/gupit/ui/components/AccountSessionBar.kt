package com.group5.gupit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.group5.gupit.data.UserProfile
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceElevated
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite

/**
 * Compact monochrome top session bar displayed across every role shell with the user's
 * role badge, signed-in email, and a direct Sign Out action.
 */
@Composable
fun AccountSessionBar(
    profile: UserProfile,
    isSigningOut: Boolean,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(GupitSurface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GupitSurfaceVariant,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Text(
                        text = profile.role.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitWhite,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = profile.email.ifBlank { profile.fullName.ifBlank { "Signed in" } },
                    style = MaterialTheme.typography.labelMedium,
                    color = GupitMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isSigningOut,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GupitBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = GupitSurfaceElevated,
                    contentColor = GupitWhite,
                    disabledContainerColor = GupitSurfaceVariant,
                    disabledContentColor = GupitMutedText
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (isSigningOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = GupitWhite,
                        trackColor = GupitBorder,
                        strokeWidth = 1.8.dp
                    )
                } else {
                    Icon(
                        imageVector = GupitIcons.SignOut,
                        contentDescription = null,
                        tint = GupitSoftWhite,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSigningOut) "Signing out" else "Sign Out",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = GupitBorder)
    }
}
