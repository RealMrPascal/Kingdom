package com.cobblemon.mod.common.pokeradar

data class TrackingQuery(
	var mode: TrackingMode = TrackingMode.GENERAL,
	var general: MutableSet<GeneralAttribute> = mutableSetOf(),
	var species: MutableList<String> = mutableListOf(),
	var shiny: Boolean = false,
	var alpha: Boolean = false,
	var maxIv: Boolean = false,
	var ability: String? = null,
	var nature: String? = null,
	var genders: MutableSet<String> = mutableSetOf(),
	var sizes: MutableSet<String> = mutableSetOf(),
	var navpointId: String? = null
) {
	fun copyDeep() = copy(
		general = general.toMutableSet(),
		species = species.toMutableList(),
		genders = genders.toMutableSet(),
		sizes = sizes.toMutableSet()
	)
}