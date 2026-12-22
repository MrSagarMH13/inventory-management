package com.ablsoft.inventory.service;

/** Content fingerprinting used to detect re-uploads of an already processed file. */
public interface ChecksumService {

    /** @return lowercase hex SHA-256 of the given bytes */
    String sha256(byte[] content);
}
