package com.interview.dao.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentRecordRepository extends JpaRepository<DocumentRecord, String> {

    long deleteByFileNameAndFileMd5Not(String fileName, String fileMd5);

    Optional<DocumentRecord> findByFileMd5(String fileMd5);
}
