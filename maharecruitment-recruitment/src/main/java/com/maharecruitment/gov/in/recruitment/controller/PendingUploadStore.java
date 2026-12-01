package com.maharecruitment.gov.in.recruitment.controller;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpSession;

/**
 * Keeps uploaded documents in the HTTP session when a form post fails server-side validation.
 * Browsers cannot re-populate {@code <input type="file">}, so the page shows the retained file
 * name and the user is not forced to select the document again.
 */
final class PendingUploadStore {

    private static final String SESSION_KEY = "HOD_INTERNAL_VACANCY_PENDING_UPLOADS";
    private static final int MAX_ENTRIES = 6;

    private PendingUploadStore() {
    }

    static final class PendingUpload implements Serializable {
        private static final long serialVersionUID = 1L;
        final String fileName;
        final String contentType;
        final byte[] content;

        PendingUpload(String fileName, String contentType, byte[] content) {
            this.fileName = fileName;
            this.contentType = contentType;
            this.content = content;
        }
    }

    /** Stores the upload and returns its token, or returns the existing token when no new file was sent. */
    static String retain(HttpSession session, MultipartFile file, String existingToken) {
        if (session == null) {
            return null;
        }
        if (file == null || file.isEmpty()) {
            return get(session, existingToken) != null ? existingToken : null;
        }
        try {
            Map<String, PendingUpload> store = store(session);
            discard(session, existingToken);
            if (store.size() >= MAX_ENTRIES) {
                store.remove(store.keySet().iterator().next());
            }
            String token = UUID.randomUUID().toString();
            String name = file.getOriginalFilename() == null
                    ? "document"
                    : new File(file.getOriginalFilename()).getName();
            store.put(token, new PendingUpload(name, file.getContentType(), file.getBytes()));
            return token;
        } catch (IOException ex) {
            return null;
        }
    }

    static PendingUpload get(HttpSession session, String token) {
        if (session == null || token == null || token.isBlank()) {
            return null;
        }
        return store(session).get(token);
    }

    static void discard(HttpSession session, String token) {
        if (session != null && token != null && !token.isBlank()) {
            store(session).remove(token);
        }
    }

    /** Restores a retained file as a MultipartFile, or returns null when nothing is retained. */
    static MultipartFile restore(HttpSession session, String token, String formFieldName) {
        PendingUpload upload = get(session, token);
        return upload == null ? null : new RetainedMultipartFile(formFieldName, upload);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, PendingUpload> store(HttpSession session) {
        Object value = session.getAttribute(SESSION_KEY);
        if (value instanceof Map<?, ?> map) {
            return (Map<String, PendingUpload>) map;
        }
        Map<String, PendingUpload> created = new LinkedHashMap<>();
        session.setAttribute(SESSION_KEY, created);
        return created;
    }

    private static final class RetainedMultipartFile implements MultipartFile {
        private final String name;
        private final PendingUpload upload;

        RetainedMultipartFile(String name, PendingUpload upload) {
            this.name = name;
            this.upload = upload;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return upload.fileName;
        }

        @Override
        public String getContentType() {
            return upload.contentType;
        }

        @Override
        public boolean isEmpty() {
            return upload.content.length == 0;
        }

        @Override
        public long getSize() {
            return upload.content.length;
        }

        @Override
        public byte[] getBytes() {
            return upload.content.clone();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(upload.content);
        }

        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), upload.content);
        }
    }
}
