package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.config.ImportProperties;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.InvalidFileException;
import com.ablsoft.inventory.support.ExcelTestFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadedFileValidatorTest {

    private final UploadedFileValidator validator =
            new UploadedFileValidator(new ImportProperties(DataSize.ofBytes(100), 10, Set.of("xlsx", "xls")));

    private static void assertCode(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(InvalidFileException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void missingFile() {
        assertCode(() -> validator.validateMetadata(null), ErrorCode.FILE_REQUIRED);
    }

    @Test
    void emptyFile() {
        assertCode(() -> validator.validateMetadata(new MockMultipartFile("file", "a.xlsx", null, new byte[0])),
                ErrorCode.FILE_EMPTY);
    }

    @Test
    void tooLarge() {
        assertCode(() -> validator.validateMetadata(new MockMultipartFile("file", "a.xlsx", null, new byte[101])),
                ErrorCode.FILE_TOO_LARGE);
    }

    @ParameterizedTest
    @CsvSource({"data.csv", "data.pdf", "data", "data.xlsx.exe"})
    void wrongExtension(String name) {
        assertCode(() -> validator.validateMetadata(new MockMultipartFile("file", name, null, new byte[10])),
                ErrorCode.INVALID_FILE_TYPE);
    }

    @ParameterizedTest
    @CsvSource({"data.xlsx", "DATA.XLSX", "old.xls"})
    void acceptedExtensions(String name) {
        assertThatCode(() -> validator.validateMetadata(new MockMultipartFile("file", name, null, new byte[10])))
                .doesNotThrowAnyException();
    }

    @Test
    void contentSignatureMustMatchExtension() {
        byte[] xlsx = ExcelTestFile.create().build();
        byte[] xls = ExcelTestFile.create().asXls().build();

        assertThatCode(() -> validator.validateContent("a.xlsx", xlsx)).doesNotThrowAnyException();
        assertThatCode(() -> validator.validateContent("a.xls", xls)).doesNotThrowAnyException();
        assertCode(() -> validator.validateContent("a.xlsx", xls), ErrorCode.INVALID_FILE_TYPE);
        assertCode(() -> validator.validateContent("a.xls", xlsx), ErrorCode.INVALID_FILE_TYPE);
        assertCode(() -> validator.validateContent("a.xlsx", "a,b,c".getBytes()), ErrorCode.INVALID_FILE_TYPE);
        assertCode(() -> validator.validateContent("a.xlsx", new byte[]{0x50}), ErrorCode.INVALID_FILE_TYPE);
    }

    @Test
    void sanitizesFileNames() {
        assertThat(UploadedFileValidator.sanitizeFileName("../../etc/passwd.xlsx")).isEqualTo("passwd.xlsx");
        assertThat(UploadedFileValidator.sanitizeFileName("C:\\Users\\me\\stock.xlsx")).isEqualTo("stock.xlsx");
        assertThat(UploadedFileValidator.sanitizeFileName(null)).isEqualTo("upload.xlsx");
        assertThat(UploadedFileValidator.sanitizeFileName("a\u0000b.xlsx")).isEqualTo("ab.xlsx");
        assertThat(UploadedFileValidator.sanitizeFileName("x".repeat(300) + ".xlsx")).hasSize(255).endsWith(".xlsx");
    }
}
