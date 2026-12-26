@file:OptIn(InternalSerializationApi::class)

package com.sqftware.gamenight.table

import kotlin.reflect.KClass
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SealedClassSerializer

/** Writes a [base] that is not sealed, since its [kinds] are not all in one package, as one that is. */
abstract class OneOf<T : Any>(name: String, base: KClass<T>, vararg kinds: Pair<KClass<out T>, KSerializer<out T>>) :
    KSerializer<T> by SealedClassSerializer(name, base, kinds.map { it.first }.toTypedArray(), kinds.map { it.second }.toTypedArray())
