package ma.olivesmart.datafeature.repository;

import ma.olivesmart.datafeature.domain.CsvTrainingRow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CsvTrainingRowRepository extends JpaRepository<CsvTrainingRow, UUID> {
    void deleteBySourceFile(String sourceFile);
    List<CsvTrainingRow> findBySourceFile(String sourceFile);
}
