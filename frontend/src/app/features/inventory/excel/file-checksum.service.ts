import { Injectable } from '@angular/core';

/** SHA-256 of a file, hex encoded – identical to the backend Sha256ChecksumService. */
@Injectable({ providedIn: 'root' })
export class FileChecksumService {
  async sha256(file: Blob): Promise<string> {
    const digest = await crypto.subtle.digest('SHA-256', await file.arrayBuffer());
    return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, '0')).join('');
  }
}
