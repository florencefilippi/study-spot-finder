package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.studyspotfinder.studyspot.model.SpotTags;

// US-15 Tags: the tag rules on their own (no web server or database needed)
class SpotTagsTest {

    @Test
    @DisplayName("tags are lowercased, trimmed and de-duplicated")
    void cleansUpTags() {
        assertThat(SpotTags.normalize("Quiet, WiFi ,quiet")).isEqualTo("quiet,wifi");
        assertThat(SpotTags.normalize("study  room, 24-7")).isEqualTo("study room,24-7");
    }

    @Test
    @DisplayName("empty input gives no tags")
    void emptyInput() {
        assertThat(SpotTags.normalize("")).isEmpty();
        assertThat(SpotTags.normalize(null)).isEmpty();
        assertThat(SpotTags.normalize(" , , ")).isEmpty();
        assertThat(SpotTags.toList(null)).isEmpty();
    }

    @Test
    @DisplayName("exactly 5 tags are allowed but 6 are not")
    void maxFiveTags() {
        assertThat(SpotTags.normalize("a,b,c,d,e")).isEqualTo("a,b,c,d,e");
        assertThatThrownBy(() -> SpotTags.normalize("a,b,c,d,e,f"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 5 tags");
    }

    @Test
    @DisplayName("a tag can be 20 characters but not 21")
    void maxTagLength() {
        assertThat(SpotTags.normalize("x".repeat(20))).hasSize(20);
        assertThatThrownBy(() -> SpotTags.normalize("x".repeat(21)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("20 characters");
    }

    @Test
    @DisplayName("symbols and HTML are rejected")
    void rejectsSymbols() {
        assertThatThrownBy(() -> SpotTags.normalize("<script>"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("letters, numbers, spaces and hyphens");
    }

    @Test
    @DisplayName("stored tags convert to a list and to the text shown in the form")
    void conversions() {
        assertThat(SpotTags.toList("quiet,wifi")).containsExactly("quiet", "wifi");
        assertThat(SpotTags.toDisplay("quiet,wifi")).isEqualTo("quiet, wifi");
    }
}
