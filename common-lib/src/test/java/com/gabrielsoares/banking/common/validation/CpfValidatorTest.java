package com.gabrielsoares.banking.common.validation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CpfValidatorTest {

    @Test
    void shouldValidateValidCpf() {
        assertThat(CpfValidator.isValid("52998224725")).isTrue();
        assertThat(CpfValidator.isValid("529.982.247-25")).isTrue();
    }

    @Test
    void shouldRejectInvalidCpf() {
        assertThat(CpfValidator.isValid("11111111111")).isFalse();
        assertThat(CpfValidator.isValid("52998224720")).isFalse();
        assertThat(CpfValidator.isValid("123")).isFalse();
        assertThat(CpfValidator.isValid(null)).isFalse();
    }
}
