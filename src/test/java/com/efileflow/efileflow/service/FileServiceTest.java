package com.efileflow.efileflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.efileflow.efileflow.dto.CreateFileRequest;
import com.efileflow.efileflow.dto.FileDetailsResponse;
import com.efileflow.efileflow.dto.FileResponse;
import com.efileflow.efileflow.entity.FileHistory;
import com.efileflow.efileflow.entity.GovernmentFile;
import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.FileAction;
import com.efileflow.efileflow.enums.FileStatus;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.exception.ResourceNotFoundException;
import com.efileflow.efileflow.repository.FileHistoryRepository;
import com.efileflow.efileflow.repository.GovernmentFileRepository;
import com.efileflow.efileflow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class FileServiceTest {

    @Mock
    private GovernmentFileRepository fileRepository;

    @Mock
    private FileHistoryRepository historyRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FileService fileService;

    private User createUser(String username, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(username);
        user.setPasswordHash("hash");
        user.setRole(role);
        return user;
    }

    private GovernmentFile createFile(String trackingId, User createdBy, FileStatus status) {
        GovernmentFile file = new GovernmentFile();
        file.setTrackingId(trackingId);
        file.setSubject("Leave request");
        file.setDescription("Details");
        file.setStatus(status);
        file.setCreatedBy(createdBy);
        return file;
    }

    @Test
    void createFileStoresSubmittedFileAndHistory() {
        User clerk = createUser("clerk1", Role.CLERK);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));
        when(fileRepository.nextTrackingNumber()).thenReturn(1L);
        when(fileRepository.save(any(GovernmentFile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FileResponse response = fileService.createFile(new CreateFileRequest("Leave request", "Details"), "clerk1");

        assertEquals("EF-" + LocalDate.now().getYear() + "-00001", response.trackingId());
        assertEquals(FileStatus.SUBMITTED, response.status());

        ArgumentCaptor<FileHistory> captor = ArgumentCaptor.forClass(FileHistory.class);
        verify(historyRepository).save(captor.capture());
        assertEquals(FileAction.CREATED, captor.getValue().getAction());
        assertNull(captor.getValue().getPreviousStatus());
        assertEquals(FileStatus.SUBMITTED, captor.getValue().getNewStatus());
    }

    @Test
    void trackingNumberIsPaddedToFiveDigits() {
        User clerk = createUser("clerk1", Role.CLERK);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));
        when(fileRepository.nextTrackingNumber()).thenReturn(42L);
        when(fileRepository.save(any(GovernmentFile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FileResponse response = fileService.createFile(new CreateFileRequest("Subject", "Details"), "clerk1");

        assertTrue(response.trackingId().endsWith("-00042"));
    }

    @Test
    void officerCannotCreateFile() {
        User officer = createUser("officer1", Role.OFFICER);
        when(userRepository.findByUsername("officer1")).thenReturn(Optional.of(officer));

        assertThrows(AccessDeniedException.class,
                () -> fileService.createFile(new CreateFileRequest("Subject", "Details"), "officer1"));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void clerkCannotViewAnotherClerksFile() {
        User clerk1 = createUser("clerk1", Role.CLERK);
        User clerk2 = createUser("clerk2", Role.CLERK);
        GovernmentFile file = createFile("EF-2026-00001", clerk2, FileStatus.SUBMITTED);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk1));
        when(fileRepository.findById(1L)).thenReturn(Optional.of(file));

        assertThrows(AccessDeniedException.class, () -> fileService.getFileDetails(1L, "clerk1"));
    }

    @Test
    void officerCanViewSubmittedFile() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile("EF-2026-00001", clerk, FileStatus.SUBMITTED);
        when(userRepository.findByUsername("officer1")).thenReturn(Optional.of(officer));
        when(fileRepository.findById(1L)).thenReturn(Optional.of(file));

        FileDetailsResponse details = fileService.getFileDetails(1L, "officer1");

        assertEquals("EF-2026-00001", details.file().trackingId());
    }

    @Test
    void officerCannotViewFileAssignedToAnotherOfficer() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer1 = createUser("officer1", Role.OFFICER);
        User officer2 = createUser("officer2", Role.OFFICER);
        GovernmentFile file = createFile("EF-2026-00001", clerk, FileStatus.UNDER_REVIEW);
        file.setAssignedOfficer(officer2);
        when(userRepository.findByUsername("officer1")).thenReturn(Optional.of(officer1));
        when(fileRepository.findById(1L)).thenReturn(Optional.of(file));

        assertThrows(AccessDeniedException.class, () -> fileService.getFileDetails(1L, "officer1"));
    }

    @Test
    void missingFileThrowsNotFound() {
        User admin = createUser("admin", Role.ADMIN);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(fileRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> fileService.getFileDetails(99L, "admin"));
    }

    @Test
    void searchFiltersByTrackingId() {
        User admin = createUser("admin", Role.ADMIN);
        User clerk = createUser("clerk1", Role.CLERK);
        GovernmentFile first = createFile("EF-2026-00001", clerk, FileStatus.SUBMITTED);
        GovernmentFile second = createFile("EF-2026-00002", clerk, FileStatus.SUBMITTED);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(fileRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(first, second));

        List<FileResponse> result = fileService.getFiles("admin", null, "00002");

        assertEquals(1, result.size());
        assertEquals("EF-2026-00002", result.get(0).trackingId());
    }
}