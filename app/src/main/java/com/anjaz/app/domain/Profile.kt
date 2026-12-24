package com.anjaz.app.domain

import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val uid: String,
    val username: String,
    val displayName: String,
    val role: String,
    val regionId: String? = null,
    val squareId: String? = null,
    val campId: String? = null,
    /** المربعات الفرعية التابعة لمربع المدير: يديرها كما يدير مربعه. */
    val subSquares: List<String> = emptyList(),
) {
    val roleEnum: Role get() = Role.entries.firstOrNull { it.name == role } ?: Role.FIELD_STAFF
    val canAssign: Boolean get() = roleEnum != Role.FIELD_STAFF

    /** مربعات نطاق المستخدم: مربعه، ومعه الفرعية إن كان مديره. */
    val squareIds: List<String> get() = listOfNotNull(squareId) + if (roleEnum == Role.SQUARE_MANAGER) subSquares else emptyList()

    fun leadsSquare(id: String?): Boolean = id != null && roleEnum == Role.SQUARE_MANAGER && id in squareIds
}
