export interface ImportResult {
  importId: number;
  fileName: string;
  checksum: string;
  importedRows: number;
  importedAt: string;
  message: string;
}

export interface ImportBatch {
  id: number;
  fileName: string;
  checksum: string;
  fileSize: number;
  rowCount: number;
  importedAt: string;
}

export interface ChecksumLookup {
  processed: boolean;
  importBatch?: ImportBatch;
}
