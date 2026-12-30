package com.efileflow.efileflow.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.efileflow.efileflow.dto.CreateFileRequest;
import com.efileflow.efileflow.dto.FileDetailsResponse;
import com.efileflow.efileflow.dto.FileResponse;
import com.efileflow.efileflow.dto.RemarksRequest;
import com.efileflow.efileflow.dto.ResubmitRequest;
import com.efileflow.efileflow.enums.FileStatus;
import com.efileflow.efileflow.service.FileService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FileResponse create(@Valid @RequestBody CreateFileRequest request, Authentication authentication) {
        return fileService.createFile(request, authentication.getName());
    }

    @GetMapping
    public List<FileResponse> list(@RequestParam(required = false) FileStatus status,
                                   @RequestParam(required = false) String search,
                                   Authentication authentication) {
        return fileService.getFiles(authentication.getName(), status, search);
    }

    @GetMapping("/{id}")
    public FileDetailsResponse details(@PathVariable Long id, Authentication authentication) {
        return fileService.getFileDetails(id, authentication.getName());
    }

    @PostMapping("/{id}/claim")
    public FileResponse claim(@PathVariable Long id, Authentication authentication) {
        return fileService.claimFile(id, authentication.getName());
    }

    @PostMapping("/{id}/approve")
    public FileResponse approve(@PathVariable Long id,
                                @Valid @RequestBody(required = false) RemarksRequest request,
                                Authentication authentication) {
        return fileService.approveFile(id, authentication.getName(), remarksOf(request));
    }

    @PostMapping("/{id}/reject")
    public FileResponse reject(@PathVariable Long id,
                               @Valid @RequestBody(required = false) RemarksRequest request,
                               Authentication authentication) {
        return fileService.rejectFile(id, authentication.getName(), remarksOf(request));
    }

    @PostMapping("/{id}/return")
    public FileResponse returnFile(@PathVariable Long id,
                                   @Valid @RequestBody(required = false) RemarksRequest request,
                                   Authentication authentication) {
        return fileService.returnFile(id, authentication.getName(), remarksOf(request));
    }

    @PostMapping("/{id}/resubmit")
    public FileResponse resubmit(@PathVariable Long id, @Valid @RequestBody ResubmitRequest request,
                                 Authentication authentication) {
        return fileService.resubmitFile(id, authentication.getName(), request);
    }

    private String remarksOf(RemarksRequest request) {
        return request == null ? null : request.remarks();
    }
}