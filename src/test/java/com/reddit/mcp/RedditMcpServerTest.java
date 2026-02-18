package com.reddit.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RedditMcpServerTest {

    @Test
    void getString_present_returnsValue() {
        Map<String, Object> args = Map.of("key", "value");
        assertEquals("value", ResultHelper.getString(args, "key"));
    }

    @Test
    void getString_missing_throws() {
        Map<String, Object> args = Map.of();
        assertThrows(IllegalArgumentException.class, () -> ResultHelper.getString(args, "key"));
    }

    @Test
    void getString_nullValue_throws() {
        Map<String, Object> args = new HashMap<>();
        args.put("key", null);
        assertThrows(IllegalArgumentException.class, () -> ResultHelper.getString(args, "key"));
    }

    @Test
    void getOptionalString_present_returnsValue() {
        Map<String, Object> args = Map.of("key", "value");
        assertEquals("value", ResultHelper.getOptionalString(args, "key", "default"));
    }

    @Test
    void getOptionalString_missing_returnsDefault() {
        Map<String, Object> args = Map.of();
        assertEquals("default", ResultHelper.getOptionalString(args, "key", "default"));
    }

    @Test
    void getOptionalString_nullValue_returnsDefault() {
        Map<String, Object> args = new HashMap<>();
        args.put("key", null);
        assertEquals("default", ResultHelper.getOptionalString(args, "key", "default"));
    }

    @Test
    void getInt_numberValue() {
        Map<String, Object> args = Map.of("key", 42);
        assertEquals(42, ResultHelper.getInt(args, "key", 0));
    }

    @Test
    void getInt_stringValue() {
        Map<String, Object> args = Map.of("key", "42");
        assertEquals(42, ResultHelper.getInt(args, "key", 0));
    }

    @Test
    void getInt_missing_returnsDefault() {
        Map<String, Object> args = Map.of();
        assertEquals(10, ResultHelper.getInt(args, "key", 10));
    }

    @Test
    void getInt_unparseable_throws() {
        Map<String, Object> args = Map.of("key", "not-a-number");
        assertThrows(NumberFormatException.class, () -> ResultHelper.getInt(args, "key", 0));
    }

    @Test
    void getBoolean_boolValue() {
        Map<String, Object> args = Map.of("key", true);
        assertTrue(ResultHelper.getBoolean(args, "key", false));
    }

    @Test
    void getBoolean_stringValue() {
        Map<String, Object> args = Map.of("key", "true");
        assertTrue(ResultHelper.getBoolean(args, "key", false));
    }

    @Test
    void getBoolean_missing_returnsDefault() {
        Map<String, Object> args = Map.of();
        assertFalse(ResultHelper.getBoolean(args, "key", false));
    }

    @Test
    void errorResult_isError() {
        var result = ResultHelper.errorResult("something went wrong");
        assertTrue(result.isError());
    }

    @Test
    void jsonResult_notError() {
        var result = ResultHelper.jsonResult(Map.of("success", true));
        assertFalse(result.isError());
    }
}
