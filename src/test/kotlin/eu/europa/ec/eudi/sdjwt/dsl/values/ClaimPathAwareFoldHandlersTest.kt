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
import eu.europa.ec.eudi.sdjwt.vc.ClaimPath
import eu.europa.ec.eudi.sdjwt.vc.ClaimPathElement
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Verifies that the [ClaimPath]s passed to the [ClaimPathAwareObjectFoldHandlers] and
 * [ClaimPathAwareArrayFoldHandlers] methods are concrete, i.e., that array elements are
 * addressed by their index without a preceding wildcard (`[*]` / `null`).
 */
class ClaimPathAwareFoldHandlersTest {

    @Test
    fun `paths for elements of a flat array are concrete`() {
        val obj =
            sdJwt {
                sdArrClaim("a") {
                    sdClaim(1)
                    sdClaim(2)
                }
            }

        val (objectHandlers, arrayHandlers) = fold(obj)

        assertEquals(listOf("[a]"), objectHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf("[a, 0]", "[a, 1]"), arrayHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf<ClaimPath?>(null), objectHandlers.emptyPaths)
        assertEquals(listOf("[a]"), arrayHandlers.emptyPaths.map { it.toString() })
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `paths for elements of a nested array are concrete`() {
        val obj =
            sdJwt {
                sdArrClaim("a") {
                    arrClaim {
                        sdClaim(1)
                    }
                }
            }

        val (objectHandlers, arrayHandlers) = fold(obj)

        assertEquals(listOf("[a]"), objectHandlers.paths.map(ClaimPath::toString))
        // Nested content is folded before the containing element's handler is invoked,
        // hence the inner element path is recorded before the outer array's path.
        assertEquals(listOf("[a, 0, 0]", "[a, 0]"), arrayHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf("[a]", "[a, 0]"), arrayHandlers.emptyPaths.map { it.toString() })
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `paths for objects within an array are concrete`() {
        val obj =
            sdJwt {
                sdArrClaim("a") {
                    objClaim {
                        sdClaim("x", 1)
                    }
                }
            }

        val (objectHandlers, arrayHandlers) = fold(obj)

        assertEquals(listOf("[a, 0]"), arrayHandlers.paths.map(ClaimPath::toString))
        // The object inside the array is folded before the array element handler is invoked,
        // hence the object attribute path is recorded before the array element's path.
        assertEquals(listOf("[a, 0, x]", "[a]"), objectHandlers.paths.map(ClaimPath::toString))
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `object paths are unaffected`() {
        val obj =
            sdJwt {
                sdObjClaim("o") {
                    sdClaim("x", 1)
                }
            }

        val (objectHandlers, arrayHandlers) = fold(obj)

        // The nested object's content is folded before the containing object's handler
        // is invoked, hence "x" is recorded before "o".
        assertEquals(listOf("[o, x]", "[o]"), objectHandlers.paths.map(ClaimPath::toString))
        assertEquals(emptyList(), arrayHandlers.paths)
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `paths for elements of a top-level array are concrete`() {
        val arr =
            buildSdJwtArray {
                sdClaim(1)
            }

        val (objectHandlers, arrayHandlers) = foldArray(arr)

        assertEquals(listOf("[0]"), arrayHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf<ClaimPath?>(null), arrayHandlers.emptyPaths)
        assertEquals(emptyList(), objectHandlers.paths)
        assertEquals(emptyList(), objectHandlers.emptyPaths)
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `paths for objects within a top-level array are concrete`() {
        val arr =
            buildSdJwtArray {
                objClaim {
                    sdClaim("x", 1)
                }
            }

        val (objectHandlers, arrayHandlers) = foldArray(arr)

        // The object inside the array is folded before the array element handler is invoked,
        // hence the object attribute path is recorded before the array element's path.
        assertEquals(listOf("[0, x]"), objectHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf("[0]"), objectHandlers.emptyPaths.map { it.toString() })
        assertEquals(listOf("[0]"), arrayHandlers.paths.map(ClaimPath::toString))
        assertEquals(listOf<ClaimPath?>(null), arrayHandlers.emptyPaths)
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    @Test
    fun `an empty top-level array folds without recording paths`() {
        val arr = buildSdJwtArray { }

        val (objectHandlers, arrayHandlers) = foldArray(arr)

        assertEquals(emptyList(), objectHandlers.paths)
        assertEquals(emptyList(), objectHandlers.emptyPaths)
        assertEquals(emptyList(), arrayHandlers.paths)
        assertEquals(listOf<ClaimPath?>(null), arrayHandlers.emptyPaths)
        assertConcretePaths(objectHandlers, arrayHandlers)
    }

    private fun fold(obj: DisclosableObject<String, JsonElement>): Pair<RecordingObjectFoldHandlers, RecordingArrayFoldHandlers> {
        val objectHandlers = RecordingObjectFoldHandlers()
        val arrayHandlers = RecordingArrayFoldHandlers()
        obj.fold(
            objectHandlers = objectHandlers,
            arrayHandlers = arrayHandlers,
            combine = { acc, _ -> acc },
        )
        return objectHandlers to arrayHandlers
    }

    private fun foldArray(arr: DisclosableArray<String, JsonElement>): Pair<RecordingObjectFoldHandlers, RecordingArrayFoldHandlers> {
        val objectHandlers = RecordingObjectFoldHandlers()
        val arrayHandlers = RecordingArrayFoldHandlers()
        arr.fold(
            objectHandlers = objectHandlers,
            arrayHandlers = arrayHandlers,
            combine = { acc, _ -> acc },
        )
        return objectHandlers to arrayHandlers
    }

    private fun assertConcretePaths(vararg recorders: PathRecorder) {
        recorders.forEach { recorder ->
            recorder.paths.forEach { path ->
                check(path.value.none { it is ClaimPathElement.AllArrayElements }) {
                    "Fold paths must be concrete but got $path"
                }
            }
        }
    }

    private interface PathRecorder {
        val paths: List<ClaimPath>
    }

    private class RecordingObjectFoldHandlers :
        ClaimPathAwareObjectFoldHandlers<JsonElement, Unit, Unit>(),
        PathRecorder {

        override val paths = mutableListOf<ClaimPath>()
        val emptyPaths = mutableListOf<ClaimPath?>()

        override fun empty(
            path: ClaimPath?,
            obj: DisclosableObject<String, JsonElement>,
        ): Pair<Unit, Unit> {
            emptyPaths += path
            return Unit to Unit
        }

        override fun ifId(
            path: ClaimPath,
            id: Disclosable<DisclosableValue.Id<String, JsonElement>>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }

        override fun ifArray(
            path: ClaimPath,
            array: Disclosable<DisclosableValue.Arr<String, JsonElement>>,
            foldedArray: Folded<String, Unit, Unit>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }

        override fun ifObject(
            path: ClaimPath,
            obj: Disclosable<DisclosableValue.Obj<String, JsonElement>>,
            foldedObject: Folded<String, Unit, Unit>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }
    }

    private class RecordingArrayFoldHandlers :
        ClaimPathAwareArrayFoldHandlers<JsonElement, Unit, Unit>(),
        PathRecorder {

        override val paths = mutableListOf<ClaimPath>()
        val emptyPaths = mutableListOf<ClaimPath?>()

        override fun empty(
            path: ClaimPath?,
            arr: DisclosableArray<String, JsonElement>,
        ): Pair<Unit, Unit> {
            emptyPaths += path
            return Unit to Unit
        }

        override fun wrapResult(elements: List<Unit>): Unit = Unit

        override fun combineMetadata(metadata: List<Unit>): Unit = Unit

        override fun ifId(
            path: ClaimPath,
            id: Disclosable<DisclosableValue.Id<String, JsonElement>>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }

        override fun ifArray(
            path: ClaimPath,
            array: Disclosable<DisclosableValue.Arr<String, JsonElement>>,
            foldedArray: Folded<String, Unit, Unit>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }

        override fun ifObject(
            path: ClaimPath,
            obj: Disclosable<DisclosableValue.Obj<String, JsonElement>>,
            foldedObject: Folded<String, Unit, Unit>,
        ): Pair<Unit, Unit> {
            paths += path
            return Unit to Unit
        }
    }
}
