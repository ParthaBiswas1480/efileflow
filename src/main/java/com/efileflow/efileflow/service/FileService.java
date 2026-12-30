package com.efileflow.efileflow.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.efileflow.efileflow.dto.CreateFileRequest;
import com.efileflow.efileflow.dto.FileDetailsResponse;
import com.efileflow.efileflow.dto.FileHistoryResponse;
import com.efileflow.efileflow.dto.FileResponse;
import com.efileflow.efileflow.dto.ResubmitRequest;
import com.efileflow.efileflow.entity.FileHistory;
import com.efileflow.efileflow.entity.GovernmentFile;
import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.FileAction;
import com.efileflow.efileflow.enums.FileStatus;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.exception.InvalidWorkflowException;
import com.efileflow.efileflow.exception.ResourceNotFoundException;
import com.efileflow.efileflow.repository.FileHistoryRepository;
import com.efileflow.efileflow.repository.GovernmentFileRepository;
import com.efileflow.efileflow.repository.UserRepository;

@Service
public class FileService {

    private final GovernmentFileRepository fileRepository;
    private final FileHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public FileService(GovernmentFileRepository fileRepository, FileHistoryRepository historyRepository,
                       UserRepository userRepository) {
        this.fileRepository = fileRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public FileResponse createFile(CreateFileRequest request, String username) {
        User clerk = getUserWithRole(username, Role.CLERK, "Only clerks can create files");

        GovernmentFile file = new GovernmentFile();
        file.setTrackingId(generateTrackingId());
        file.setSubject(request.subject());
        file.setDescription(request.description());
        file.setStatus(FileStatus.SUBMITTED);
        file.setCreatedBy(clerk);
        GovernmentFile saved = fileRepository.save(file);

        historyRepository.save(new FileHistory(saved, clerk, FileAction.CREATED, null, FileStatus.SUBMITTED, null));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<FileResponse> getFiles(String username, FileStatus status, String search) {
        User user = getUser(username);

        List<GovernmentFile> files = switch (user.getRole()) {
            case ADMIN -> fileRepository.findAllByOrderByCreatedAtDesc();
            case CLERK -> fileRepository.findByCreatedByUsernameOrderByCreatedAtDesc(username);
            case OFFICER -> fileRepository.findAvailableOrAssignedTo(FileStatus.SUBMITTED, username);
        };

        return files.stream()
                .filter(file -> status == null || file.getStatus() == status)
                .filter(file -> search == null || search.isBlank()
                        || file.getTrackingId().toLowerCase().contains(search.trim().toLowerCase()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FileDetailsResponse getFileDetails(Long id, String username) {
        User user = getUser(username);
        GovernmentFile file = getFile(id);

        if (!canView(user, file)) {
            throw new AccessDeniedException("You are not allowed to view this file");
        }

        List<FileHistoryResponse> history = historyRepository.findByFileIdOrderByCreatedAtAsc(file.getId()).stream()
                .map(entry -> new FileHistoryResponse(entry.getAction(), entry.getPreviousStatus(),
                        entry.getNewStatus(), entry.getPerformedBy().getUsername(), entry.getRemarks(),
                        entry.getCreatedAt()))
                .toList();

        return new FileDetailsResponse(toResponse(file), history);
    }

    @Transactional
    public FileResponse claimFile(Long id, String username) {
        User officer = getUserWithRole(username, Role.OFFICER, "Only officers can claim files");
        GovernmentFile file = getFile(id);
        requireStatus(file, FileStatus.SUBMITTED);

        file.setAssignedOfficer(officer);
        return changeStatus(file, officer, FileAction.CLAIMED, FileStatus.UNDER_REVIEW, null);
    }

    @Transactional
    public FileResponse approveFile(Long id, String username, String remarks) {
        User officer = getUserWithRole(username, Role.OFFICER, "Only officers can approve files");
        GovernmentFile file = getFile(id);
        requireStatus(file, FileStatus.UNDER_REVIEW);
        requireAssignedTo(file, officer);

        return changeStatus(file, officer, FileAction.APPROVED, FileStatus.APPROVED, remarks);
    }

    @Transactional
    public FileResponse rejectFile(Long id, String username, String remarks) {
        requireRemarks(remarks);
        User officer = getUserWithRole(username, Role.OFFICER, "Only officers can reject files");
        GovernmentFile file = getFile(id);
        requireStatus(file, FileStatus.UNDER_REVIEW);
        requireAssignedTo(file, officer);

        return changeStatus(file, officer, FileAction.REJECTED, FileStatus.REJECTED, remarks);
    }

    @Transactional
    public FileResponse returnFile(Long id, String username, String remarks) {
        requireRemarks(remarks);
        User officer = getUserWithRole(username, Role.OFFICER, "Only officers can return files");
        GovernmentFile file = getFile(id);
        requireStatus(file, FileStatus.UNDER_REVIEW);
        requireAssignedTo(file, officer);

        return changeStatus(file, officer, FileAction.RETURNED, FileStatus.RETURNED, remarks);
    }

    @Transactional
    public FileResponse resubmitFile(Long id, String username, ResubmitRequest request) {
        User clerk = getUserWithRole(username, Role.CLERK, "Only clerks can resubmit files");
        GovernmentFile file = getFile(id);

        if (!file.getCreatedBy().getUsername().equals(clerk.getUsername())) {
            throw new AccessDeniedException("You can only resubmit your own files");
        }
        requireStatus(file, FileStatus.RETURNED);

        file.setSubject(request.subject());
        file.setDescription(request.description());
        file.setAssignedOfficer(null);
        return changeStatus(file, clerk, FileAction.RESUBMITTED, FileStatus.SUBMITTED, null);
    }

    private FileResponse changeStatus(GovernmentFile file, User user, FileAction action, FileStatus newStatus,
                                      String remarks) {
        FileStatus previousStatus = file.getStatus();
        file.setStatus(newStatus);
        GovernmentFile saved = fileRepository.save(file);

        historyRepository.save(new FileHistory(saved, user, action, previousStatus, newStatus, remarks));
        return toResponse(saved);
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new AccessDeniedException("Unknown user"));
    }

    private User getUserWithRole(String username, Role role, String message) {
        User user = getUser(username);
        if (user.getRole() != role) {
            throw new AccessDeniedException(message);
        }
        return user;
    }

    private GovernmentFile getFile(Long id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("File not found"));
    }

    private void requireStatus(GovernmentFile file, FileStatus expected) {
        if (file.getStatus() != expected) {
            throw new InvalidWorkflowException(
                    "File is " + file.getStatus() + " but must be " + expected + " for this action");
        }
    }

    private void requireAssignedTo(GovernmentFile file, User officer) {
        if (file.getAssignedOfficer() == null
                || !file.getAssignedOfficer().getUsername().equals(officer.getUsername())) {
            throw new AccessDeniedException("This file is not assigned to you");
        }
    }

    private void requireRemarks(String remarks) {
        if (remarks == null || remarks.isBlank()) {
            throw new IllegalArgumentException("Remarks are required");
        }
    }

    private boolean canView(User user, GovernmentFile file) {
        return switch (user.getRole()) {
            case ADMIN -> true;
            case CLERK -> file.getCreatedBy().getUsername().equals(user.getUsername());
            case OFFICER -> file.getStatus() == FileStatus.SUBMITTED
                    || (file.getAssignedOfficer() != null
                        && file.getAssignedOfficer().getUsername().equals(user.getUsername()));
        };
    }

    private String generateTrackingId() {
        return String.format("EF-%d-%05d", LocalDate.now().getYear(), fileRepository.nextTrackingNumber());
    }

    private FileResponse toResponse(GovernmentFile file) {
        String officer = file.getAssignedOfficer() == null ? null : file.getAssignedOfficer().getUsername();
        return new FileResponse(file.getId(), file.getTrackingId(), file.getSubject(), file.getDescription(),
                file.getStatus(), file.getCreatedBy().getUsername(), officer, file.getCreatedAt(),
                file.getUpdatedAt());
    }
}