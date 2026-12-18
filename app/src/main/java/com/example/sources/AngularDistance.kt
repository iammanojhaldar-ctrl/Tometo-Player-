/*
 * Adapted from Spotify Annoy, src/annoylib.h, Angular::distance.
 * Copyright (c) 2013 Spotify AB. Licensed under Apache-2.0.
 * https://www.apache.org/licenses/LICENSE-2.0
 * See assets/third_party/annoy.txt for the license and upstream revision.
 * Modified for sparse Kotlin profiles, with limits for floating point roundoff.
 */
package com.example.sources

import kotlin.math.sqrt

/** Squared distance of two normalized vectors. Zero vectors carry no preference. */
internal fun angularDistanceSquared(dot: Double, normSquaredA: Double, normSquaredB: Double): Double {
    val product = normSquaredA * normSquaredB
    if (product <= 0.0) return 2.0
    return (2.0 - 2.0 * dot / sqrt(product)).coerceIn(0.0, 4.0)
}
