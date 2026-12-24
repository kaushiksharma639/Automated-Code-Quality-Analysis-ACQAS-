package ACQAS.demo.controller;

import ACQAS.demo.dto.AnalysisDtos.AnalysisDetailDto;
import ACQAS.demo.dto.AnalysisDtos.AnalysisSummaryDto;
import ACQAS.demo.dto.AnalysisDtos.AnalyzeRequest;
import ACQAS.demo.dto.AnalysisDtos.ComparisonDto;
import ACQAS.demo.entity.User;
import ACQAS.demo.service.AnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AnalysisController {

	private final AnalysisService analysisService;

	public AnalysisController(AnalysisService analysisService) {
		this.analysisService = analysisService;
	}

	@GetMapping("/health")
	public Map<String, String> health() {
		return Map.of("status", "UP", "service", "ACQAS");
	}

	@GetMapping("/analyses")
	public List<AnalysisSummaryDto> listHistory(@AuthenticationPrincipal User user) {
		return analysisService.listHistory(user);
	}

	@PostMapping("/analyses")
	@ResponseStatus(HttpStatus.CREATED)
	public AnalysisDetailDto analyzeCode(
			@AuthenticationPrincipal User user,
			@Valid @RequestBody AnalyzeRequest request
	) {
		return analysisService.runAndSave(user, request);
	}

	@PostMapping(value = "/analyses/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public AnalysisDetailDto uploadAndAnalyze(
			@AuthenticationPrincipal User user,
			@RequestParam("file") MultipartFile file,
			@RequestParam(value = "title", required = false) String title,
			@RequestParam(value = "aiProvider", required = false) String aiProvider,
			@RequestParam(value = "aiApiKey", required = false) String aiApiKey,
			@RequestParam(value = "aiModel", required = false) String aiModel
	) {
		if (file == null || file.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
		}
		String code;
		try {
			code = new String(file.getBytes(), StandardCharsets.UTF_8);
		} catch (IOException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded file");
		}
		if (code.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file contains no code");
		}
		String filename = file.getOriginalFilename();
		AnalyzeRequest request = new AnalyzeRequest(title, filename, code, aiProvider, aiApiKey, aiModel);
		return analysisService.runAndSave(user, request);
	}

	@GetMapping("/analyses/{id}")
	public AnalysisDetailDto getDetail(
			@AuthenticationPrincipal User user,
			@PathVariable Long id
	) {
		return analysisService.getDetail(user, id);
	}

	@DeleteMapping("/analyses/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteAnalysis(
			@AuthenticationPrincipal User user,
			@PathVariable Long id
	) {
		analysisService.deleteAnalysis(user, id);
	}

	@GetMapping("/analyses/compare")
	public ComparisonDto compareRuns(
			@AuthenticationPrincipal User user,
			@RequestParam Long baselineId,
			@RequestParam Long currentId
	) {
		return analysisService.compare(user, baselineId, currentId);
	}
}
