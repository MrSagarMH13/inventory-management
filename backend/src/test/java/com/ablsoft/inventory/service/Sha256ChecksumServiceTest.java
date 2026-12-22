package com.ablsoft.inventory.service;

import com.ablsoft.inventory.service.impl.Sha256ChecksumService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class Sha256ChecksumServiceTest {

    private final ChecksumService service = new Sha256ChecksumService();

    @Test
    void producesKnownLowercaseHexDigest() {
        assertThat(service.sha256("abc".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void emptyInputHasWellKnownDigest() {
        assertThat(service.sha256(new byte[0]))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    }

    @Test
    void anySingleByteChangeChangesTheDigest() {
        assertThat(service.sha256(new byte[]{1, 2, 3})).isNotEqualTo(service.sha256(new byte[]{1, 2, 4}));
    }
}
