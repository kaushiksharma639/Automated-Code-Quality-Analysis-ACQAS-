package ACQAS.demo.repository;

import ACQAS.demo.entity.CodeAnalysis;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CodeAnalysisRepository extends JpaRepository<CodeAnalysis, Long> {

	List<CodeAnalysis> findAllByUserIdOrderByCreatedAtDesc(Long userId);

	@EntityGraph(attributePaths = "issues")
	Optional<CodeAnalysis> findWithIssuesByIdAndUserId(Long id, Long userId);
}
