package com.rideapp.auth.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenHashingTest {

    @Test
    void tokensAreRandomAndUrlSafe() {
        String a = TokenHashing.newToken();
        String b = TokenHashing.newToken();
        assertThat(a).hasSize(43).matches("[A-Za-z0-9_-]+").isNotEqualTo(b);
    }

    @Test
    void hashIsSha256Hex() {
        assertThat(TokenHashing.sha256("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
