package com.devapplab.di

import com.devapplab.service.payment.CaptureWindowProvider
import com.devapplab.model.EmailConfig
import com.devapplab.model.EmailDomainPolicyConfig
import com.devapplab.model.AppCheckConfig
import com.devapplab.model.MatchInviteConfig
import com.devapplab.model.MatchPaymentConfig
import com.devapplab.model.StripeConfig
import com.devapplab.model.WebhookConfig
import com.devapplab.model.PiiCryptoConfig
import com.devapplab.model.auth.AppleAuthConfig
import com.devapplab.model.auth.GoogleAuthConfig
import com.devapplab.service.auth.mfa.DemoMfaConfig
import com.devapplab.service.auth.mfa.MfaRateLimitConfig
import com.devapplab.utils.loadDomainResource
import com.devapplab.utils.toDomainSet
import io.ktor.server.config.ApplicationConfig
import org.koin.dsl.module
import org.slf4j.LoggerFactory

private val configLogger = LoggerFactory.getLogger("AppCheckConfig")

val configModule = module {
    single(createdAtStart = true) {
        val config = get<ApplicationConfig>()
        val webClientId = config.propertyOrNull("googleAuth.webClientId")
            ?.getString()
            ?.trim()
            .orEmpty()

        require(webClientId.isNotBlank()) {
            "GOOGLE_OAUTH_WEB_CLIENT_ID is required for Google authentication."
        }

        GoogleAuthConfig(webClientId = webClientId)
    }
    single(createdAtStart = true) {
        val config = get<ApplicationConfig>()
        val clientId = config.propertyOrNull("appleAuth.clientId")?.getString()?.trim().orEmpty()
        val teamId = config.propertyOrNull("appleAuth.teamId")?.getString()?.trim().orEmpty()
        val keyId = config.propertyOrNull("appleAuth.keyId")?.getString()?.trim().orEmpty()
        val privateKeyBase64 = config.propertyOrNull("appleAuth.privateKeyBase64")?.getString()?.trim().orEmpty()

        require(clientId.isNotBlank()) { "APPLE_SIGN_IN_CLIENT_ID is required for Apple authentication." }
        require(teamId.isNotBlank()) { "APPLE_SIGN_IN_TEAM_ID is required for Apple authentication." }
        require(keyId.isNotBlank()) { "APPLE_SIGN_IN_KEY_ID is required for Apple authentication." }
        require(privateKeyBase64.isNotBlank()) { "APPLE_SIGN_IN_PRIVATE_KEY_BASE64 is required for Apple authentication." }

        AppleAuthConfig(clientId = clientId, teamId = teamId, keyId = keyId, privateKeyBase64 = privateKeyBase64)
    }
    single {
        val config = get<ApplicationConfig>()
        PiiCryptoConfig(
            encryptionKeyBase64 = config.property("pii.encryptionKey").getString(),
            lookupPepperBase64 = config.property("pii.lookupPepper").getString(),
            keyVersion = config.propertyOrNull("pii.keyVersion")?.getString()?.trim().orEmpty().ifBlank { "v1" },
            previousEncryptionKeys = config.propertyOrNull("pii.previousEncryptionKeys")?.getString()
                .orEmpty()
                .split(',')
                .mapNotNull { entry -> entry.trim().takeIf(String::isNotBlank)?.split(':', limit = 2) }
                .associate { (version, key) -> version.trim() to key.trim() }
        )
    }
    single(createdAtStart = true) {
        val config = get<ApplicationConfig>()
        val enabled = config.propertyOrNull("appCheck.enabled")?.getString()?.toBooleanStrictOrNull() ?: true
        val enforce = config.propertyOrNull("appCheck.enforce")?.getString()?.toBooleanStrictOrNull() ?: true
        val projectNumber = config.propertyOrNull("appCheck.projectNumber")?.getString().orEmpty()

        if (enforce && !enabled) {
            val message = "Invalid App Check configuration: appCheck.enforce requires appCheck.enabled=true."
            configLogger.error(message)
            throw IllegalStateException(message)
        }
        if (enabled && projectNumber.isBlank()) {
            val message = "Invalid App Check configuration: FIREBASE_PROJECT_NUMBER is required when App Check is enabled."
            configLogger.error(message)
            throw IllegalStateException(message)
        }

        AppCheckConfig(
            enabled = enabled,
            enforce = enforce,
            projectNumber = projectNumber,
            allowedAppIds = config.propertyOrNull("appCheck.allowedAppIds")
                ?.getString()
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()
        )
    }

    single {
        val config = get<ApplicationConfig>()
        MatchPaymentConfig(
            maxJoinPaymentWindowHours = config.propertyOrNull("match.payment.maxJoinWindowHours")
                ?.getString()
                ?.toLongOrNull()
                ?: 120,
            captureWindowHoursSource = get<CaptureWindowProvider>()::hours
        )
    }

    single {
        val config = get<ApplicationConfig>()
        CaptureWindowProvider(
            fallbackHours = config.propertyOrNull("match.payment.captureWindowHours")
                ?.getString()
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
                ?: 6
        )
    }

    single {
        val config = get<ApplicationConfig>()
        MatchInviteConfig(
            enabled = config.propertyOrNull("match.invite.enabled")?.getString()?.trim()?.toBooleanStrictOrNull() ?: true,
            milestonesHours = MatchInviteConfig.parseMilestones(config.propertyOrNull("match.invite.milestonesHours")?.getString()),
            intervalMinutes = config.propertyOrNull("match.invite.intervalMinutes")
                ?.getString()
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
                ?: 15
        )
    }

    single {
        val config = get<ApplicationConfig>()
        MfaRateLimitConfig(
            minWaitSeconds = config.property("mfa.rateLimit.minWaitSeconds").getString().toLong(),
            maxAttempts = config.property("mfa.lockout.maxAttempts").getString().toInt(),
            timeWindowHours = config.property("mfa.lockout.timeWindowHours").getString().toLong(),
            lockDurationMinutes = config.property("mfa.lockout.lockDurationMinutes").getString().toInt()
        )
    }
    single(createdAtStart = true) {
        val config = get<ApplicationConfig>()
        val enabled = config.propertyOrNull("demoMfa.enabled")?.getString()?.trim()?.toBooleanStrictOrNull() ?: false
        if (!enabled) return@single DemoMfaConfig()

        val email = config.propertyOrNull("demoMfa.email")?.getString()?.trim().orEmpty()
        val code = config.propertyOrNull("demoMfa.code")?.getString()?.trim().orEmpty()

        require(email.isNotBlank()) { "DEMO_MFA_EMAIL is required when DEMO_MFA_ENABLED=true." }
        require(code.length == DemoMfaConfig.CODE_LENGTH && code.all(Char::isDigit)) {
            "DEMO_MFA_CODE must be exactly ${DemoMfaConfig.CODE_LENGTH} digits when DEMO_MFA_ENABLED=true."
        }
        configLogger.warn("Demo MFA shortcut is ENABLED for a single account. Disable after App Review.")

        DemoMfaConfig(enabled = true, email = email, code = code)
    }
    single {
        val config = get<ApplicationConfig>()
        EmailConfig(
            apiToken = config.property("email.apiToken").getString(),
            fromEmail = config.property("email.fromEmail").getString(),
            fromName = "InterFut"
        )
    }
    single {
        val config = get<ApplicationConfig>()
        EmailDomainPolicyConfig(
            enforceAllowlist = config.propertyOrNull("email.domainPolicy.enforceAllowlist")
                ?.getString()
                ?.toBooleanStrictOrNull()
                ?: false,
            allowedDomains = loadDomainResource("email_allowed_domains.txt") +
                config.propertyOrNull("email.domainPolicy.allowedDomains")
                    ?.getString()
                    .toDomainSet(),
            blockedDomains = loadDomainResource("email_blocked_domains.txt") +
                config.propertyOrNull("email.domainPolicy.blockedDomains")
                    ?.getString()
                    .toDomainSet()
        )
    }
    single {
        val config = get<ApplicationConfig>()
        StripeConfig(
            apiKey = config.propertyOrNull("payment.stripe.apiKey")?.getString() ?: "",
            publishableKey = config.propertyOrNull("payment.stripe.publishableKey")?.getString() ?: ""
        )
    }

    single {
        val config = get<ApplicationConfig>()
        WebhookConfig(
            webhookSecret = config.propertyOrNull("payment.stripe.webhookSecret")?.getString() ?: "",
        )
    }
}
