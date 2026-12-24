/*
 * Copyright (c) 2023-2026 European Commission
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package eu.europa.ec.eudi.sdjwt.dsl.values

import eu.europa.ec.eudi.sdjwt.dsl.Disclosable

/**
 * A segment of a path used during a fold operation over a disclosable structure.
 *
 * Paths produced while folding are always concrete: [Claim] addresses a named attribute
 * (object key) and [ArrayElement] addresses an array element by its zero-based index.
 *
 * @param K the type of claim names
 */
sealed interface PathSegment<out K> {

    /**
     * A named attribute (object key).
     *
     * @param key the name of the attribute
     */
    data class Claim<K>(
        val key: K,
    ) : PathSegment<K>

    /**
     * An element of an array, addressed by its zero-based index.
     *
     * @param index the zero-based index of the array element
     */
    data class ArrayElement(
        val index: Int,
    ) : PathSegment<Nothing>
}

/**
 * Enhanced context object for fold operations that includes path tracking and metadata.
 *
 * @param R The result type of the fold operation
 * @param M The type of metadata stored in the context
 * @property path The current path in the structure
 * @property result The result of the fold operation
 * @property metadata Additional metadata for the fold operation
 */
data class Folded<out K, out M, out R>(
    val path: List<PathSegment<K>> = emptyList(),
    val metadata: M,
    val result: R,
)

/**
 * Interface defining path-aware handlers for folding a DisclosableObject.
 * Each function receives the current path and returns an EnhancedFoldContext.
 *
 * @param K The type of keys in the disclosable object
 * @param A The type of values in the disclosable object
 * @param R The result type of the fold operation
 * @param M The type of metadata stored in the context
 */
interface ObjectFoldHandlers<K, in A, M, R> {
    /**
     * Provides the empty context for folding an object.
     *
     * @param path The current path in the structure
     * @param obj The object being folded
     * @return The empty fold context
     */
    fun empty(
        path: List<PathSegment<K>>,
        obj: DisclosableObject<K, A>,
    ): Folded<K, M, R>

    /**
     * Handles a selectively disclosable primitive value
     *
     * @param path The current path in the structure
     * @param key The key of the current element
     * @param id The primitive value
     * @return The fold context with the result and metadata
     */
    fun ifId(
        path: List<PathSegment<K>>,
        key: K,
        id: Disclosable<DisclosableValue.Id<K, A>>,
    ): Folded<K, M, R>

    /**
     * Handles a selectively disclosable array
     *
     * @param path The current path in the structure
     * @param key The key of the current element
     * @param array The array value
     * @param foldedArray The result of folding the array
     * @return The fold context with the result and metadata
     */
    fun ifArray(
        path: List<PathSegment<K>>,
        key: K,
        array: Disclosable<DisclosableValue.Arr<K, A>>,
        foldedArray: Folded<K, M, R>,
    ): Folded<K, M, R>

    /**
     * Handles a selectively disclosable object
     *
     * @param path The current path in the structure
     * @param key The key of the current element
     * @param obj The object value
     * @param foldedObject The result of folding the object
     * @return The fold context with the result and metadata
     */
    fun ifObject(
        path: List<PathSegment<K>>,
        key: K,
        obj: Disclosable<DisclosableValue.Obj<K, A>>,
        foldedObject: Folded<K, M, R>,
    ): Folded<K, M, R>
}

interface ArrayFoldHandlers<K, in A, M, R> {
    /**
     * Provides the empty context for folding an array.
     *
     * @param array The array being folded
     * @param path The current path in the structure
     * @return The empty fold context
     */
    fun empty(
        path: List<PathSegment<K>>,
        array: DisclosableArray<K, A>,
    ): Folded<K, M, R>

    /**
     * Wraps a list of individual element results into the final result type for an array.
     *
     * @param elements The results of folding individual elements
     * @return The combined result for the array
     */
    fun wrapResult(elements: List<R>): R

    /**
     * Combines metadata from individual array elements into a single metadata for the array.
     *
     * @param metadata The metadata gathered from folding individual elements
     * @return The combined metadata for the array
     */
    fun combineMetadata(metadata: List<M>): M

    /**
     * Handles a selectively disclosable primitive value
     *
     * @param path The current path in the structure
     * @param index The index of the current element in the array
     * @param id The primitive value
     * @return The fold context with the result and metadata
     */
    fun ifId(
        path: List<PathSegment<K>>,
        index: Int,
        id: Disclosable<DisclosableValue.Id<K, A>>,
    ): Folded<K, M, R>

    /**
     * Handles a selectively disclosable array
     *
     * @param path The current path in the structure
     * @param index The index of the current element in the array
     * @param array The array value
     * @param foldedArray The result of folding the array
     * @return The fold context with the result and metadata
     */
    fun ifArray(
        path: List<PathSegment<K>>,
        index: Int,
        array: Disclosable<DisclosableValue.Arr<K, A>>,
        foldedArray: Folded<K, M, R>,
    ): Folded<K, M, R>

    /**
     * Handles a selectively disclosable object
     *
     * @param path The current path in the structure
     * @param index The index of the current element in the array
     * @param obj The object value
     * @param foldedObject The result of folding the object
     * @return The fold context with the result and metadata
     */
    fun ifObject(
        path: List<PathSegment<K>>,
        index: Int,
        obj: Disclosable<DisclosableValue.Obj<K, A>>,
        foldedObject: Folded<K, M, R>,
    ): Folded<K, M, R>
}

/**
 * Enhanced fold function for DisclosableObject that includes path tracking and post-processing.
 *
 * @param objectHandlers Handlers for processing object elements
 * @param arrayHandlers Handlers for processing array elements
 * @param combine Function to combine fold results from sibling object properties.
 * @param postProcess Optional function to post-process the fold result
 * @return The result of the fold operation
 */
fun <K, A, R, M> DisclosableObject<K, A>.fold(
    objectHandlers: ObjectFoldHandlers<K, A, M, R>,
    arrayHandlers: ArrayFoldHandlers<K, A, M, R>,
    combine: (Folded<K, M, R>, Folded<K, M, R>) -> Folded<K, M, R>,
    postProcess: (Folded<K, M, R>) -> Folded<K, M, R> = { it },
): Folded<K, M, R> {
    val context =
        Fold(
            objectHandlers,
            arrayHandlers,
            combine,
            postProcess,
        )
    return context.foldObject(this to emptyList())
}

/**
 * Enhanced fold function for DisclosableArray that includes path tracking and post-processing.
 *
 * @param objectHandlers Handlers for processing object elements
 * @param arrayHandlers Handlers for processing array elements
 * @param combine Function to combine fold results from sibling object properties.
 * @param postProcess Optional function to post-process the fold result
 * @return The result of the fold operation
 */
fun <K, A, R, M> DisclosableArray<K, A>.fold(
    objectHandlers: ObjectFoldHandlers<K, A, M, R>,
    arrayHandlers: ArrayFoldHandlers<K, A, M, R>,
    combine: (Folded<K, M, R>, Folded<K, M, R>) -> Folded<K, M, R>,
    postProcess: (Folded<K, M, R>) -> Folded<K, M, R> = { it },
): Folded<K, M, R> {
    val context =
        Fold(
            objectHandlers,
            arrayHandlers,
            combine,
            postProcess,
        )
    return context.foldArray(this to emptyList())
}

//
// Implementation
//

/**
 * Private implementation class for the enhanced fold operation.
 * This class handles the recursive traversal of disclosable structures with path tracking.
 *
 * @param K The type of keys in the disclosable object
 * @param A The type of values in the disclosable structure
 * @param R The result type of the fold operation
 * @param M The type of metadata stored in the context
 * @property objectHandlers Handlers for processing object elements
 * @property arrayHandlers Handlers for processing array elements
 * @property combine Function to combine fold results
 */
private class Fold<K, A, R, M>(
    private val objectHandlers: ObjectFoldHandlers<K, A, M, R>,
    private val arrayHandlers: ArrayFoldHandlers<K, A, M, R>,
    private val combine: (Folded<K, M, R>, Folded<K, M, R>) -> Folded<K, M, R>,
    private val postProcess: (Folded<K, M, R>) -> Folded<K, M, R>,
) {
    // DeepRecursiveFunction for folding objects with path tracking
    val foldObject: DeepRecursiveFunction<Pair<DisclosableObject<K, A>, List<PathSegment<K>>>, Folded<K, M, R>> =
        DeepRecursiveFunction { (obj, currentPath) ->
            val emptyFolded = objectHandlers.empty(currentPath, obj)
            val result =
                obj.content.entries.fold(emptyFolded) { acc, (key, disclosableElement) ->
                    val keyPath = currentPath + PathSegment.Claim(key)
                    val folded =
                        when (val disclosableValue = disclosableElement.value) {
                            is DisclosableValue.Id<K, A> -> {
                                @Suppress("UNCHECKED_CAST")
                                val id = disclosableElement as Disclosable<DisclosableValue.Id<K, A>>
                                objectHandlers.ifId(currentPath, key, id)
                            }

                            is DisclosableValue.Arr<K, A> -> {
                                @Suppress("UNCHECKED_CAST")
                                val array = disclosableElement as Disclosable<DisclosableValue.Arr<K, A>>
                                val foldedArray = foldArray.callRecursive(disclosableValue.value to keyPath)
                                objectHandlers.ifArray(currentPath, key, array, foldedArray)
                            }

                            is DisclosableValue.Obj<K, A> -> {
                                @Suppress("UNCHECKED_CAST")
                                val obj = disclosableElement as Disclosable<DisclosableValue.Obj<K, A>>
                                val foldedObj = callRecursive(disclosableValue.value to keyPath)
                                objectHandlers.ifObject(currentPath, key, obj, foldedObj)
                            }
                        }
                    combine(acc, folded)
                }
            postProcess(result)
        }

    // DeepRecursiveFunction for folding arrays with path tracking
    val foldArray: DeepRecursiveFunction<Pair<DisclosableArray<K, A>, List<PathSegment<K>>>, Folded<K, M, R>> =
        DeepRecursiveFunction { (arr, currentPath) ->
            val emptyFolded = arrayHandlers.empty(currentPath, arr)

            val elementResults = mutableListOf<R>()
            val elementMetadata = mutableListOf<M>()
            elementMetadata.add(emptyFolded.metadata)

            arr.content.forEachIndexed { index, disclosableElement ->
                val elementPath = currentPath + PathSegment.ArrayElement(index)
                val folded =
                    when (val disclosableValue = disclosableElement.value) {
                        is DisclosableValue.Id<K, A> -> {
                            @Suppress("UNCHECKED_CAST")
                            val id = disclosableElement as Disclosable<DisclosableValue.Id<K, A>>
                            arrayHandlers.ifId(currentPath, index, id)
                        }

                        is DisclosableValue.Arr<K, A> -> {
                            @Suppress("UNCHECKED_CAST")
                            val array = disclosableElement as Disclosable<DisclosableValue.Arr<K, A>>
                            val foldedArray = callRecursive(disclosableValue.value to elementPath)
                            arrayHandlers.ifArray(currentPath, index, array, foldedArray)
                        }

                        is DisclosableValue.Obj<K, A> -> {
                            @Suppress("UNCHECKED_CAST")
                            val obj = disclosableElement as Disclosable<DisclosableValue.Obj<K, A>>
                            val foldedObj = foldObject.callRecursive(disclosableValue.value to elementPath)
                            arrayHandlers.ifObject(currentPath, index, obj, foldedObj)
                        }
                    }
                elementResults.add(folded.result)
                elementMetadata.add(folded.metadata)
            }

            // Use the handlers to construct the final array result and combine metadata
            val finalArrayResult = arrayHandlers.wrapResult(elementResults)
            val finalArrayMetadata = arrayHandlers.combineMetadata(elementMetadata)

            val result =
                Folded(
                    path = currentPath,
                    metadata = finalArrayMetadata,
                    result = finalArrayResult,
                )
            postProcess(result)
        }
}
