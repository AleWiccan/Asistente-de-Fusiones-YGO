package com.ygobd.fusionassistant

/** Carta tal como se muestra en listas. */
data class CardLite(
    val id: Int,
    val name: String,
    val games: String,
    val type: String?,
    val attribute: String?,
    val level: Int?,
    val attack: Int?,
    val defense: Int?,
    val password: String?,
    val img: String?
)

/** Ficha completa de una carta (datos de la variante canonica). */
data class CardFull(
    val id: Int,
    val name: String,
    val games: String,
    val type: String?,
    val attribute: String?,
    val level: Int?,
    val attack: Int?,
    val defense: Int?,
    val star1: String?,
    val star2: String?,
    val password: String?,
    val description: String?,
    val img: String?
)

/** Una de las variantes de la carta (la misma carta en YFM y/o FL). */
data class Variant(
    val id: Int,
    val game: String,
    val type: String?,
    val attribute: String?,
    val level: Int?,
    val attack: Int?,
    val defense: Int?,
    val star1: String?,
    val star2: String?,
    val password: String?,
    val description: String?
)

/** "Esta carta + otra => resultado" */
data class FusionOf(
    val other: CardLite,
    val result: CardLite,
    val games: String
)

/** "A + B => esta carta" */
data class WayToMake(
    val a: CardLite,
    val b: CardLite,
    val games: String
)

/** Combinacion posible dentro de una seleccion de cartas. */
data class ComboHit(
    val a: CardLite,
    val b: CardLite,
    val result: CardLite,
    val games: String,
    val componentIndices: List<Int> = emptyList()
)

/** Combinacion guardada en favoritos. */
data class SavedCombo(
    val label: String,
    val ids: List<Int>
)

/**
 * Carta que se puede añadir a la mano: una carta del mazo, o una carta que se
 * obtiene fusionando dos cartas del mazo ([recipes] guarda esas fusiones).
 */
data class HandOption(
    val card: CardLite,
    val inDeck: Boolean,
    val recipes: List<ComboHit>
)
