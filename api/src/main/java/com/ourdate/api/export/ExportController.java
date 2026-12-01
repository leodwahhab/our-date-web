package com.ourdate.api.export;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import com.ourdate.api.export.ExportService.DataExport;
import com.ourdate.api.user.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Download my data": everything the user owns, as one JSON document. */
@RestController
public class ExportController {

	public record DataExportResponse(@NotNull @Schema(example = ExportService.FORMAT) String format,
			@NotNull Instant exportedAt,
			@NotNull @Schema(description = "One entry per feature: profile, couple, and later places, visits, dates.") Map<String, Object> sections) {

		static DataExportResponse of(DataExport export) {
			return new DataExportResponse(export.format(), export.exportedAt(), export.sections());
		}

	}

	private final ExportService exports;

	public ExportController(ExportService exports) {
		this.exports = exports;
	}

	@GetMapping("/api/me/export")
	@Operation(operationId = "exportMyData", summary = "Download my data as JSON",
			description = "The caller's own data from every feature. Never the partner's.")
	public ResponseEntity<DataExportResponse> export(CurrentUser user) {
		DataExport export = this.exports.export(user.id());
		String filename = "ourdate-export-" + export.exportedAt().atOffset(ZoneOffset.UTC).toLocalDate() + ".json";
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
			.body(DataExportResponse.of(export));
	}

}
