import { TestBed } from '@angular/core/testing';
import { FileChecksumService } from './file-checksum.service';

describe('FileChecksumService', () => {
  it('computes the same SHA-256 hex digest as the backend', async () => {
    const service = TestBed.inject(FileChecksumService);
    await expect(service.sha256(new Blob(['abc']))).resolves.toBe('ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');
    await expect(service.sha256(new Blob([]))).resolves.toBe('e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
  });
});
