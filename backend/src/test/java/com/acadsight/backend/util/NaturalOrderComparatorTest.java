package com.acadsight.backend.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NaturalOrderComparatorTest {

    private List<String> sorted(String... values) {
        List<String> list = new ArrayList<>(List.of(values));
        list.sort(NaturalOrderComparator.INSTANCE);
        return list;
    }

    @Test
    void ordersNumbersNumericallyNotAlphabetically() {
        assertThat(sorted("10", "2", "1", "21", "3"))
                .containsExactly("1", "2", "3", "10", "21");
    }

    @Test
    void ordersMixedTextAndNumbers() {
        assertThat(sorted("Class 10", "Class 2", "Class 1"))
                .containsExactly("Class 1", "Class 2", "Class 10");
    }

    @Test
    void ordersSectionLettersCaseInsensitively() {
        assertThat(sorted("b", "A", "C"))
                .containsExactly("A", "b", "C");
    }
}
