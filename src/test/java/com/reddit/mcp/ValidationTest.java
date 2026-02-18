package com.reddit.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ValidationTest {

    @ParameterizedTest
    @ValueSource(strings = {"programming", "AskReddit", "test_sub", "a", "A_1_b"})
    void validateSubreddit_validNames(String sub) {
        assertDoesNotThrow(() -> Validation.validateSubreddit(sub));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab cd", "a/b", "aaaaaaaaaaaaaaaaaaaaaa", "<script>", "r/programming", "sub!"})
    void validateSubreddit_invalidNames(String sub) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateSubreddit(sub));
    }

    @ParameterizedTest
    @ValueSource(strings = {"spez", "test-user_1", "abc", "A-B_c"})
    void validateUsername_validNames(String user) {
        assertDoesNotThrow(() -> Validation.validateUsername(user));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "a b", "aaaaaaaaaaaaaaaaaaaaa", "user/name", "u!"})
    void validateUsername_invalidNames(String user) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateUsername(user));
    }

    @Test
    void validateThingId_allTypes() {
        for (int i = 1; i <= 6; i++) {
            String id = "t" + i + "_abc123";
            assertDoesNotThrow(() -> Validation.validateThingId(id, null));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"t3_abc", "t1_xyz789", "t5_a"})
    void validateThingId_validIds(String id) {
        assertDoesNotThrow(() -> Validation.validateThingId(id, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "t7_abc", "t3_ABC", "t3_ab cd", "t0_abc", "3_abc"})
    void validateThingId_invalidIds(String id) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateThingId(id, null));
    }

    @Test
    void validateThingId_correctPrefix() {
        assertDoesNotThrow(() -> Validation.validateThingId("t3_abc", "t3_"));
    }

    @Test
    void validateThingId_wrongPrefix() {
        assertThrows(IllegalArgumentException.class,
                () -> Validation.validateThingId("t1_abc", "t3_"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"hot", "new", "top", "rising", "controversial", "best"})
    void validateSort_validSorts(String sort) {
        assertDoesNotThrow(() -> Validation.validateSort(sort));
    }

    @Test
    void validateSort_null_isValid() {
        assertDoesNotThrow(() -> Validation.validateSort(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "random", "HOT", "New"})
    void validateSort_invalidSorts(String sort) {
        assertThrows(IllegalArgumentException.class, () -> Validation.validateSort(sort));
    }

    @Test
    void clampLimit_boundaries() {
        assertEquals(1, Validation.clampLimit(Integer.MIN_VALUE));
        assertEquals(1, Validation.clampLimit(0));
        assertEquals(1, Validation.clampLimit(1));
        assertEquals(50, Validation.clampLimit(50));
        assertEquals(100, Validation.clampLimit(100));
        assertEquals(100, Validation.clampLimit(101));
        assertEquals(100, Validation.clampLimit(Integer.MAX_VALUE));
    }

    @Test
    void clampDepth_boundaries() {
        assertEquals(0, Validation.clampDepth(Integer.MIN_VALUE));
        assertEquals(0, Validation.clampDepth(-1));
        assertEquals(0, Validation.clampDepth(0));
        assertEquals(5, Validation.clampDepth(5));
        assertEquals(10, Validation.clampDepth(10));
        assertEquals(10, Validation.clampDepth(11));
        assertEquals(10, Validation.clampDepth(Integer.MAX_VALUE));
    }
}
