package com.yuan.mallportal.pricing;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutSelectionParserTest {
    private final CheckoutSelectionParser parser = new CheckoutSelectionParser();

    @Test
    void parsesChoicesAndLeavesDuplicateMergingToNormalizer() {
        assertEquals(List.of(new SkuSelection(101, 1), new SkuSelection(102, 2), new SkuSelection(101, 3)),
                parser.parse(" 101:1, 102:2 ,101:3 "));
    }

    @Test
    void rejectsMissingMalformedOrOutOfRangeInput() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(null));
        for (String bad : List.of("", "101", "101:1,", "101:1:2", "abc:1", "0:1", "101:0",
                "101:1000", "999999999999999999999:1", "101:999999999999999")) {
            assertThrows(IllegalArgumentException.class, () -> parser.parse(bad));
        }
    }

    @Test
    void boundsRawChoiceCount() {
        String tooMany = String.join(",", java.util.Collections.nCopies(101, "101:1"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(tooMany));
    }
}
