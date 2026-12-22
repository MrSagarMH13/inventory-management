package com.ablsoft.inventory.integration;

import com.ablsoft.inventory.controller.ApiPaths;
import com.ablsoft.inventory.repository.ImportBatchRepository;
import com.ablsoft.inventory.repository.ProductRepository;
import com.ablsoft.inventory.service.ChecksumService;
import com.ablsoft.inventory.support.ExcelTestFile;
import com.ablsoft.inventory.support.TestClocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end through HTTP, services, Flyway schema and the database (H2, PostgreSQL mode). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImportFlowIntegrationTest {

    private static final LocalDate TODAY = TestClocks.TODAY;

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return TestClocks.FIXED;
        }
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private ImportBatchRepository importBatchRepository;
    @Autowired
    private ChecksumService checksumService;

    @BeforeEach
    void cleanDatabase() {
        productRepository.deleteAllInBatch();
        importBatchRepository.deleteAllInBatch();
    }

    private ResultActions upload(String name, byte[] content) throws Exception {
        return mockMvc.perform(multipart(ApiPaths.IMPORTS).file(new MockMultipartFile("file", name,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content)));
    }

    private static byte[] validFile() {
        return ExcelTestFile.create()
                .row("SKU-1", "Mouse", "Electronics", TODAY.minusDays(10), 20, 5)
                .row("SKU-2", "Desk", "Furniture", "=TEXT(DATE(2026,6,10),\"yyyy-mm-dd\")", "=150*2", "=1+1")
                .row("SKU-1", "Mouse", "Electronics", TODAY.minusDays(40), "$19.99", "10")
                .build();
    }

    @Test
    void importsFileThenServesPagedSortedProductsAndSummary() throws Exception {
        upload("stock.xlsx", validFile())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedRows").value(3));

        mockMvc.perform(get(ApiPaths.PRODUCTS).param("sortBy", "stockAgeDays").param("direction", "desc").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].stockAgeDays").value(40))
                .andExpect(jsonPath("$.content[0].unitPrice").value(19.99))
                .andExpect(jsonPath("$.content[1].stockAgeDays").value(20))
                .andExpect(jsonPath("$.content[1].unitPrice").value(300.00));

        // 20*5 + 300*2 + 19.99*10 = 899.90 ; ages 10, 20, 40 -> 23.3
        mockMvc.perform(get(ApiPaths.PRODUCTS + ApiPaths.PRODUCTS_SUMMARY))
                .andExpect(jsonPath("$.totalProducts").value(3))
                .andExpect(jsonPath("$.totalQuantity").value(17))
                .andExpect(jsonPath("$.totalInventoryValue").value(899.90))
                .andExpect(jsonPath("$.averageStockAgeDays").value(23.3));

        mockMvc.perform(get(ApiPaths.IMPORTS))
                .andExpect(jsonPath("$[0].fileName").value("stock.xlsx"))
                .andExpect(jsonPath("$[0].rowCount").value(3));
    }

    @Test
    void sameFileUploadedTwiceIsRejectedEvenWithADifferentName() throws Exception {
        byte[] file = validFile();
        upload("stock.xlsx", file).andExpect(status().isCreated());

        upload("renamed-copy.xlsx", file)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_FILE"))
                .andExpect(jsonPath("$.message", containsString("stock.xlsx")));

        assertThat(productRepository.count()).isEqualTo(3);
        mockMvc.perform(get(ApiPaths.IMPORTS + "/checksums/{c}", checksumService.sha256(file)))
                .andExpect(jsonPath("$.processed").value(true));
    }

    @Test
    void recordsAlreadyInTheSystemAreRejected() throws Exception {
        upload("first.xlsx", validFile()).andExpect(status().isCreated());
        byte[] second = ExcelTestFile.create()
                .row("SKU-1", "Mouse", "Electronics", TODAY.minusDays(10), 20, 5)     // exact duplicate
                .row("sku-2", "Desk v2", "Furniture", LocalDate.of(2026, 6, 10), 300, 2) // key conflict
                .row("SKU-3", "New", "Furniture", TODAY, 1, 1)
                .build();

        upload("second.xlsx", second)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RECORD"))
                .andExpect(jsonPath("$.details", hasSize(2)))
                .andExpect(jsonPath("$.details[0].code").value("RECORD_EXISTS"))
                .andExpect(jsonPath("$.details[1].code").value("KEY_CONFLICT"));

        assertThat(productRepository.count()).isEqualTo(3);
        assertThat(importBatchRepository.count()).isEqualTo(1);
    }

    @Test
    void duplicatesInsideTheFileAreRejected() throws Exception {
        byte[] file = ExcelTestFile.create()
                .validRow("A", TODAY)
                .validRow("A", TODAY)
                .build();

        upload("dups.xlsx", file)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details[0].code").value("DUPLICATE_ROW"));
        assertThat(productRepository.count()).isZero();
    }

    @Test
    void invalidRowsRejectTheWholeFileAndCanBeRetriedAfterFixing() throws Exception {
        byte[] invalid = ExcelTestFile.create()
                .validRow("A", TODAY)
                .row("B", "Name", "Cat", TODAY, "=1/0", 1)
                .build();

        upload("bad.xlsx", invalid)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EXCEL_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].row").value(3))
                .andExpect(jsonPath("$.details[0].code").value("FORMULA_ERROR"));
        assertThat(productRepository.count()).isZero();
        assertThat(importBatchRepository.count()).isZero();

        byte[] fixed = ExcelTestFile.create().validRow("A", TODAY).row("B", "Name", "Cat", TODAY, 1, 1).build();
        upload("bad.xlsx", fixed).andExpect(status().isCreated());
    }

    @Test
    void wrongHeadersAreRejected() throws Exception {
        upload("x.xlsx", ExcelTestFile.create().headers("A", "B").row(1, 2).build())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_EXCEL_FORMAT"));
    }

    @Test
    void nonExcelContentIsRejected() throws Exception {
        upload("data.xlsx", "sku,name\n1,2".getBytes())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));
        upload("data.csv", validFile())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));
        upload("empty.xlsx", new byte[0])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_EMPTY"));
    }

    @Test
    void templateRoundTrip() throws Exception {
        byte[] template = mockMvc.perform(get(ApiPaths.IMPORTS + ApiPaths.IMPORTS_TEMPLATE))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        upload("template.xlsx", template)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("no data rows")));
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
