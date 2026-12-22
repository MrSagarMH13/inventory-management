package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.config.ImportProperties;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.InvalidFileException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.Locale;

/**
 * File level checks done before any parsing: presence, size, extension and the binary
 * signature ("magic bytes"), so a renamed .csv/.pdf can never reach the Excel parser.
 */
@Component
public class UploadedFileValidator {

    private static final byte[] XLSX_SIGNATURE = {0x50, 0x4B, 0x03, 0x04}; // ZIP "PK\3\4"
    private static final byte[] XLS_SIGNATURE = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0,
            (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1}; // OLE2 compound document

    private final ImportProperties properties;

    public UploadedFileValidator(ImportProperties properties) {
        this.properties = properties;
    }

    /** Validates metadata (cheap) – call before reading the content. */
    public void validateMetadata(MultipartFile file) {
        if (file == null) {
            throw new InvalidFileException(ErrorCode.FILE_REQUIRED);
        }
        if (file.isEmpty() || file.getSize() == 0) {
            throw new InvalidFileException(ErrorCode.FILE_EMPTY);
        }
        long max = properties.maxFileSize().toBytes();
        if (file.getSize() > max) {
            throw new InvalidFileException(ErrorCode.FILE_TOO_LARGE,
                    "The file is %d bytes; the maximum allowed is %d bytes.".formatted(file.getSize(), max));
        }
        String extension = extensionOf(file.getOriginalFilename());
        if (!properties.allowedExtensions().contains(extension)) {
            throw new InvalidFileException(ErrorCode.INVALID_FILE_TYPE,
                    "'%s' is not an Excel file. Allowed extensions: %s."
                            .formatted(sanitizeFileName(file.getOriginalFilename()),
                                    String.join(", ", properties.allowedExtensions().stream().sorted().toList())));
        }
    }

    /** Verifies that the bytes really are the workbook type the extension claims. */
    public void validateContent(String originalFileName, byte[] content) {
        String extension = extensionOf(originalFileName);
        byte[] expected = "xls".equals(extension) ? XLS_SIGNATURE : XLSX_SIGNATURE;
        if (content.length < expected.length || !Arrays.equals(content, 0, expected.length, expected, 0, expected.length)) {
            throw new InvalidFileException(ErrorCode.INVALID_FILE_TYPE,
                    "The file content is not a valid .%s workbook.".formatted(extension));
        }
    }

    public static String sanitizeFileName(String originalFileName) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(originalFileName == null ? "" : originalFileName));
        if (name == null || name.isBlank()) {
            return "upload.xlsx";
        }
        name = name.replaceAll("[\\p{Cntrl}]", "");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    static String extensionOf(String fileName) {
        String extension = StringUtils.getFilenameExtension(fileName == null ? "" : fileName.strip());
        return extension == null ? "" : extension.toLowerCase(Locale.ROOT);
    }
}
