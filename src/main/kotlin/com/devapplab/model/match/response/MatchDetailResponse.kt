package com.devapplab.model.match.response

import com.devapplab.model.field.FieldType
import com.devapplab.model.field.FootwearType
import com.devapplab.model.field.response.FieldImageResponse
import com.devapplab.model.location.Location
import com.devapplab.model.match.GenderType
import com.devapplab.model.match.MatchStatus
import com.devapplab.model.match.MatchWhatsAppGuest
import com.devapplab.model.user.PlayerLevel
import com.devapplab.utils.UUIDSerializer
import kotlinx.serialization.Serializable
import java.util.*

@Serializable
data class MatchDetailResponse(
    @Serializable(with = UUIDSerializer::class)
    val id: UUID,
    @Serializable(with = UUIDSerializer::class)
    val fieldId: UUID? = null,
    val minPlayersRequired: Int? = null,
    val playerLevel: PlayerLevel = PlayerLevel.ANY,
    val fieldName: String,
    val startTime: Long,
    val endTime: Long,
    val originalPriceInCents: Long,
    val totalDiscountInCents: Long,
    val priceInCents: Long, // Final price
    val genderType: GenderType,
    val status: MatchStatus,
    val teamAScore: Int? = null,
    val teamBScore: Int? = null,
    val goalBreakdown: MatchGoalBreakdownResponse? = null,
    val bestPlayer: MatchBestPlayerResponse? = null,
    val maxPlayers: Int,
    val availableSpots: Int,
    val teams: TeamSummaryResponse,
    val teamVisuals: TeamVisualsResponse? = null,
    val location: Location?,
    val footwearType: FootwearType?,
    val fieldType: FieldType?,
    val hasParking: Boolean,
    val extraInfo: String?,
    val description: String,
    val rules: String,
    val fieldImages: List<FieldImageResponse> = emptyList(),
    /** Who runs the match. Stripped for guests by `GuestMatchSanitizer`. */
    val organizer: MatchOrganizerResponse? = null,
    val whatsappGuests: List<MatchWhatsAppGuest> = emptyList(),
    val canCompleteWithoutMvp: Boolean = false,
    /** Hours before kick-off at which held payments are charged; leaving after it keeps the payment. */
    val captureWindowHours: Long? = null
)

@Serializable
data class MatchOrganizerResponse(
    @Serializable(with = UUIDSerializer::class)
    val userId: UUID,
    val name: String,
    val lastName: String,
    val avatarUrl: String? = null
)

@Serializable
data class MatchGoalBreakdownResponse(
    val teamA: TeamGoalBreakdownResponse,
    val teamB: TeamGoalBreakdownResponse
)

@Serializable
data class TeamGoalBreakdownResponse(
    val playerGoals: List<PlayerGoalResponse>,
    val externalGoals: Int
)

@Serializable
data class PlayerGoalResponse(
    @Serializable(with = UUIDSerializer::class)
    val userId: UUID,
    val name: String,
    val goals: Int
)

@Serializable
data class MatchBestPlayerResponse(
    @Serializable(with = UUIDSerializer::class)
    val userId: UUID,
    val name: String
)
