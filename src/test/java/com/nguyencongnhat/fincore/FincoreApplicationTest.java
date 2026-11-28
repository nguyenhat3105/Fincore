package com.nguyencongnhat.fincore;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FincoreApplicationTest {

    @Test
    void exposesApplicationEntryPoint() {
        assertThat(FincoreApplication.class).isNotNull();
    }
}
