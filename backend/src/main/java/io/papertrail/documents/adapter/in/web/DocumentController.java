package io.papertrail.documents.adapter.in.web;

import io.papertrail.api.generated.DocumentsApi;
import io.papertrail.api.generated.model.DocumentFolder;
import io.papertrail.api.generated.model.PermitDocumentType;
import io.papertrail.documents.adapter.in.DocumentMapper;
import io.papertrail.documents.application.DocumentDesk;
import io.papertrail.documents.domain.DocumentCheck;
import io.papertrail.identity.SignedInUser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Upload and download of the documents of an application. */
@RestController
class DocumentController implements DocumentsApi {

    private final DocumentDesk desk;
    private final SignedInUser signedInUser;

    DocumentController(DocumentDesk desk, SignedInUser signedInUser) {
        this.desk = desk;
        this.signedInUser = signedInUser;
    }

    @Override
    public ResponseEntity<DocumentFolder> getDocuments(UUID applicationId) {
        var folder = desk.open(applicationId, signedInUser.get());
        return ResponseEntity.ok(new DocumentFolder(DocumentMapper.toApi(folder))
                .note(folder.check().flatMap(DocumentCheck::note).orElse(null)));
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<Void> uploadDocument(UUID applicationId, PermitDocumentType documentType, MultipartFile file) {
        desk.upload(
                applicationId,
                DocumentMapper.toDomain(documentType),
                file.getOriginalFilename(),
                read(file),
                signedInUser.get());
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("hasRole('APPLICANT')")
    public ResponseEntity<Void> resubmitDocuments(UUID applicationId) {
        desk.resubmit(applicationId, signedInUser.get());
        return ResponseEntity.noContent().build();
    }

    /** Always a download, never shown inside our pages, because we don't know what is in the file. */
    @Override
    public ResponseEntity<Resource> downloadDocument(UUID applicationId, PermitDocumentType documentType) {
        var download = desk.download(applicationId, DocumentMapper.toDomain(documentType), signedInUser.get());
        var disposition = ContentDisposition.attachment()
                .filename(download.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(download.size())
                .body(new InputStreamResource(download.content()));
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
