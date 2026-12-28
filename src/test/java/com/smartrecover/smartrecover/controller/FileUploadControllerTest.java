package com.smartrecover.smartrecover.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FileUploadControllerTest {

    @TempDir
    Path tempDir;

    @Test
    void uploadFile_acceptsValidPngWithCorrectMagicBytes() {
        FileUploadController controller = new FileUploadController(tempDir.toString());
        byte[] validPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", validPng);

        ResponseEntity<?> res = controller.uploadFile(file);
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) res.getBody();
        assertNotNull(body);
        assertTrue(body.get("url").startsWith("/api/files/"));
        assertTrue(body.get("fileName").endsWith(".png"));

        ResponseEntity<?> served = controller.serveApiFile(body.get("fileName"));
        assertEquals(HttpStatus.OK, served.getStatusCode());
        assertEquals("nosniff", served.getHeaders().getFirst("X-Content-Type-Options"));
    }

    @Test
    void uploadFile_rejectsHtmlSvgAndSpoofedPng() {
        FileUploadController controller = new FileUploadController(tempDir.toString());

        MockMultipartFile html = new MockMultipartFile("file", "xss.html", "text/html", "<script>alert(1)</script>".getBytes());
        assertEquals(HttpStatus.BAD_REQUEST, controller.uploadFile(html).getStatusCode());

        MockMultipartFile svg = new MockMultipartFile("file", "bad.svg", "image/svg+xml", "<svg onload=alert(1)/>".getBytes());
        assertEquals(HttpStatus.BAD_REQUEST, controller.uploadFile(svg).getStatusCode());

        MockMultipartFile spoofedPng = new MockMultipartFile("file", "fake.png", "image/png", "<html>not an image</html>".getBytes());
        assertEquals(HttpStatus.BAD_REQUEST, controller.uploadFile(spoofedPng).getStatusCode());
    }

    @Test
    void serveApiFile_blocksPathTraversal() {
        FileUploadController controller = new FileUploadController(tempDir.toString());
        assertEquals(HttpStatus.BAD_REQUEST, controller.serveApiFile("../../application.properties").getStatusCode());
    }
}
