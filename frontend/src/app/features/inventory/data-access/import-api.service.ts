import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../../../core/config/api.config';
import { SKIP_GLOBAL_ERROR_TOAST } from '../../../core/interceptors/http-context.tokens';
import { ChecksumLookup, ImportBatch, ImportResult } from '../models/import.model';

@Injectable({ providedIn: 'root' })
export class ImportApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  readonly templateUrl = this.baseUrl + API_ENDPOINTS.importTemplate;

  upload(file: File): Observable<ImportResult> {
    const body = new FormData();
    body.append('file', file, file.name);
    // the import panel renders every failure itself, including 5xx
    return this.http.post<ImportResult>(this.baseUrl + API_ENDPOINTS.imports, body, {
      context: new HttpContext().set(SKIP_GLOBAL_ERROR_TOAST, true),
    });
  }

  lookupChecksum(checksum: string): Observable<ChecksumLookup> {
    return this.http.get<ChecksumLookup>(this.baseUrl + API_ENDPOINTS.importChecksum(checksum), {
      context: new HttpContext().set(SKIP_GLOBAL_ERROR_TOAST, true),
    });
  }

  recentImports(): Observable<ImportBatch[]> {
    return this.http.get<ImportBatch[]>(this.baseUrl + API_ENDPOINTS.imports);
  }
}
