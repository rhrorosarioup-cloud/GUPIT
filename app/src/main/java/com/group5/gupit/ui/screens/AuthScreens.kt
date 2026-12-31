package com.group5.gupit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.group5.gupit.data.SignUpRole
import com.group5.gupit.ui.components.GupitIcons
import com.group5.gupit.ui.theme.GUPITTheme
import com.group5.gupit.ui.theme.GupitBlack
import com.group5.gupit.ui.theme.GupitBorder
import com.group5.gupit.ui.theme.GupitMutedText
import com.group5.gupit.ui.theme.GupitSoftWhite
import com.group5.gupit.ui.theme.GupitSurface
import com.group5.gupit.ui.theme.GupitSurfaceElevated
import com.group5.gupit.ui.theme.GupitSurfaceVariant
import com.group5.gupit.ui.theme.GupitWhite

/**
 * Monochrome Sign In screen with inline unverified-email handling and quick navigation to Sign Up.
 */
@Composable
fun SignInScreen(
    initialEmail: String = "",
    isLoading: Boolean = false,
    errorMessage: String? = null,
    isUnverifiedEmailError: Boolean = false,
    infoMessage: String? = null,
    onSignIn: (email: String, password: String) -> Unit = { _, _ -> },
    onOpenVerifyEmail: (email: String) -> Unit = {},
    onNavigateToSignUp: () -> Unit = {},
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val displayedError = localError ?: errorMessage

    fun submit() {
        val trimmedEmail = email.trim()
        when {
            trimmedEmail.isEmpty() || !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
                localError = "Enter a valid email address."
            }
            password.isEmpty() -> {
                localError = "Enter your password."
            }
            else -> {
                localError = null
                onSignIn(trimmedEmail, password)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GupitBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        AuthBrandHeader(
            eyebrow = "FACE-FIRST HAIRCUT STUDIO",
            subtitle = "Sign in to access your workspace."
        )

        Spacer(modifier = Modifier.height(28.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "SIGN IN",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = "Welcome back",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GupitWhite
                    )
                }

                if (!infoMessage.isNullOrBlank()) {
                    AuthNoticeBanner(
                        eyebrow = "NOTICE",
                        message = infoMessage
                    )
                }

                if (!displayedError.isNullOrBlank()) {
                    AuthNoticeBanner(
                        eyebrow = if (isUnverifiedEmailError && localError == null) {
                            "EMAIL NOT VERIFIED"
                        } else {
                            "UNABLE TO SIGN IN"
                        },
                        message = displayedError,
                        actionLabel = if (isUnverifiedEmailError && localError == null && email.isNotBlank()) {
                            "Resend verification email"
                        } else {
                            null
                        },
                        onAction = {
                            onOpenVerifyEmail(email.trim())
                        }
                    )
                }

                MonochromeTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        localError = null
                        onClearError()
                    },
                    label = "Email",
                    placeholder = "you@example.com",
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                MonochromePasswordField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                        onClearError()
                    },
                    label = "Password",
                    placeholder = "Enter your password",
                    visible = passwordVisible,
                    onToggleVisible = { passwordVisible = !passwordVisible },
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                Button(
                    onClick = { submit() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GupitWhite,
                        contentColor = GupitBlack,
                        disabledContainerColor = GupitSurfaceElevated,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GupitWhite,
                            trackColor = GupitBorder,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Signing in...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "New to GUPIT?",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
            TextButton(
                onClick = onNavigateToSignUp,
                enabled = !isLoading
            ) {
                Text(
                    text = "Create account",
                    style = MaterialTheme.typography.labelLarge,
                    color = GupitWhite
                )
            }
        }
    }
}

/**
 * Monochrome Sign Up screen collecting Full Name, Email, Password, and a 2-option
 * segmented role selector (Customer or Barbershop Owner / Barber). System Admin is never exposed.
 */
@Composable
fun SignUpScreen(
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onSignUp: (fullName: String, email: String, password: String, role: SignUpRole) -> Unit = { _, _, _, _ -> },
    onNavigateToSignIn: () -> Unit = {},
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var selectedRoleName by rememberSaveable { mutableStateOf(SignUpRole.CUSTOMER.name) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedRole = SignUpRole.entries.firstOrNull { it.name == selectedRoleName }
        ?: SignUpRole.CUSTOMER
    val displayedError = localError ?: errorMessage

    fun submit() {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim()
        when {
            trimmedName.length < 2 -> {
                localError = "Enter your full name."
            }
            trimmedEmail.isEmpty() || !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
                localError = "Enter a valid email address."
            }
            password.length < 6 -> {
                localError = "Password must be at least 6 characters."
            }
            else -> {
                localError = null
                onSignUp(trimmedName, trimmedEmail, password, selectedRole)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GupitBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        AuthBrandHeader(
            eyebrow = "CREATE ACCOUNT",
            subtitle = "Choose your role and verify your email to get started."
        )

        Spacer(modifier = Modifier.height(24.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACCOUNT TYPE",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )

                    RoleSegmentedSelector(
                        selectedRole = selectedRole,
                        enabled = !isLoading,
                        onSelect = { role ->
                            selectedRoleName = role.name
                            localError = null
                            onClearError()
                        }
                    )

                    Text(
                        text = when (selectedRole) {
                            SignUpRole.CUSTOMER -> "Customer: AI face scan, style recommendations, and saved looks."
                            SignUpRole.BARBER_OWNER -> "Barbershop Owner / Barber: Manage shop profile, queue, and Cut Card QR."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitMutedText
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = GupitBorder)

                if (!displayedError.isNullOrBlank()) {
                    AuthNoticeBanner(
                        eyebrow = "UNABLE TO CREATE ACCOUNT",
                        message = displayedError
                    )
                }

                MonochromeTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        localError = null
                        onClearError()
                    },
                    label = "Full Name",
                    placeholder = "Juan Dela Cruz",
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )

                MonochromeTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        localError = null
                        onClearError()
                    },
                    label = "Email",
                    placeholder = "you@example.com",
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                MonochromePasswordField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                        onClearError()
                    },
                    label = "Password",
                    placeholder = "Minimum 6 characters",
                    visible = passwordVisible,
                    onToggleVisible = { passwordVisible = !passwordVisible },
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )

                Button(
                    onClick = { submit() },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GupitWhite,
                        contentColor = GupitBlack,
                        disabledContainerColor = GupitSurfaceElevated,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GupitWhite,
                            trackColor = GupitBorder,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Creating account...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = "Create Account",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Already have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = GupitMutedText
            )
            TextButton(
                onClick = onNavigateToSignIn,
                enabled = !isLoading
            ) {
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.labelLarge,
                    color = GupitWhite
                )
            }
        }
    }
}

/**
 * Post-signup monochrome screen instructing the user to verify their email address.
 */
@Composable
fun VerifyEmailScreen(
    email: String,
    isResending: Boolean = false,
    resendFeedback: String? = null,
    resendError: String? = null,
    onResendVerification: () -> Unit = {},
    onBackToSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GupitBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = GupitSurface,
            border = BorderStroke(1.dp, GupitBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    color = GupitSurfaceVariant,
                    border = BorderStroke(1.dp, GupitBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = GupitIcons.Mail,
                            contentDescription = null,
                            tint = GupitWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Text(
                    text = "EMAIL VERIFICATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = GupitMutedText
                )

                Text(
                    text = "Verify Your Email",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GupitWhite,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = buildString {
                        append("We sent a confirmation link to ")
                        append(email.ifBlank { "your email address" })
                        append(". Open the link in your inbox to verify your account, then return here to sign in.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText,
                    textAlign = TextAlign.Center
                )

                if (!resendFeedback.isNullOrBlank()) {
                    AuthNoticeBanner(
                        eyebrow = "VERIFICATION SENT",
                        message = resendFeedback
                    )
                }

                if (!resendError.isNullOrBlank()) {
                    AuthNoticeBanner(
                        eyebrow = "RESEND FAILED",
                        message = resendError
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onBackToSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GupitWhite,
                        contentColor = GupitBlack
                    )
                ) {
                    Text(
                        text = "Back to Sign In",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onResendVerification,
                    enabled = !isResending && email.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GupitBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GupitSurfaceElevated,
                        contentColor = GupitWhite,
                        disabledContainerColor = GupitSurfaceVariant,
                        disabledContentColor = GupitMutedText
                    )
                ) {
                    if (isResending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = GupitWhite,
                            trackColor = GupitBorder,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sending...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = "Resend Verification Email",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

/**
 * Monochrome boot screen displayed while restoring a persisted session and fetching `public.profiles`.
 */
@Composable
fun SessionRestoreScreen(
    errorMessage: String? = null,
    onRetry: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GupitBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (errorMessage == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "GUPIT",
                    style = MaterialTheme.typography.displaySmall,
                    color = GupitWhite
                )
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = GupitWhite,
                    trackColor = GupitBorder,
                    strokeWidth = 2.2.dp
                )
                Text(
                    text = "Restoring your workspace...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = GupitSurface,
                border = BorderStroke(1.dp, GupitBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "SESSION RESTORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = GupitMutedText
                    )
                    Text(
                        text = "Couldn't verify your session",
                        style = MaterialTheme.typography.titleLarge,
                        color = GupitWhite,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GupitMutedText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GupitWhite,
                            contentColor = GupitBlack
                        )
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GupitBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = GupitSurfaceElevated,
                            contentColor = GupitWhite
                        )
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthBrandHeader(
    eyebrow: String,
    subtitle: String
) {
    Column {
        Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelSmall,
            color = GupitMutedText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "GUPIT",
            style = MaterialTheme.typography.displaySmall,
            color = GupitWhite
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(1.5.dp)
                .background(GupitWhite)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = GupitMutedText
        )
    }
}

@Composable
private fun RoleSegmentedSelector(
    selectedRole: SignUpRole,
    enabled: Boolean,
    onSelect: (SignUpRole) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = GupitBlack,
        border = BorderStroke(1.dp, GupitBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SignUpRole.entries.forEach { role ->
                val isSelected = role == selectedRole
                Surface(
                    onClick = { if (enabled) onSelect(role) },
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) GupitWhite else GupitBlack,
                    border = if (isSelected) {
                        BorderStroke(1.dp, GupitWhite)
                    } else {
                        null
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = role.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) GupitBlack else GupitMutedText,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthNoticeBanner(
    eyebrow: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = GupitSurfaceVariant,
        border = BorderStroke(1.dp, GupitSoftWhite.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = GupitWhite
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = GupitSoftWhite
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GupitBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GupitSurface,
                        contentColor = GupitWhite
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MonochromeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = GupitMutedText
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText.copy(alpha = 0.7f)
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = GupitWhite),
            shape = RoundedCornerShape(12.dp),
            colors = monochromeTextFieldColors(),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions
        )
    }
}

@Composable
private fun MonochromePasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = GupitMutedText
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GupitMutedText.copy(alpha = 0.7f)
                )
            },
            trailingIcon = {
                Text(
                    text = if (visible) "Hide" else "Show",
                    style = MaterialTheme.typography.labelMedium,
                    color = GupitSoftWhite,
                    modifier = Modifier
                        .clickable(enabled = enabled, onClick = onToggleVisible)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            },
            visualTransformation = if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = GupitWhite),
            shape = RoundedCornerShape(12.dp),
            colors = monochromeTextFieldColors(),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions
        )
    }
}

@Composable
private fun monochromeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = GupitWhite,
    unfocusedTextColor = GupitWhite,
    disabledTextColor = GupitMutedText,
    focusedContainerColor = GupitBlack,
    unfocusedContainerColor = GupitBlack,
    disabledContainerColor = GupitSurfaceVariant,
    cursorColor = GupitWhite,
    focusedBorderColor = GupitWhite,
    unfocusedBorderColor = GupitBorder,
    disabledBorderColor = GupitBorder
)

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun SignInScreenPreview() {
    GUPITTheme {
        SignInScreen(
            errorMessage = "Your email is not verified yet. Open the confirmation link sent to your inbox.",
            isUnverifiedEmailError = true
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun SignUpScreenPreview() {
    GUPITTheme {
        SignUpScreen()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun VerifyEmailScreenPreview() {
    GUPITTheme {
        VerifyEmailScreen(email = "juan@gupit.ph")
    }
}
