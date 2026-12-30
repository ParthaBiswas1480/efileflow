package com.efileflow.efileflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.efileflow.efileflow.dto.FileResponse;
import com.efileflow.efileflow.dto.ResubmitRequest;
import com.efileflow.efileflow.entity.FileHistory;
import com.efileflow.efileflow.entity.GovernmentFile;
import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.FileAction;
import com.efileflow.efileflow.enums.FileStatus;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.exception.InvalidWorkflowException;
import com.efileflow.efileflow.repository.FileHistoryRepository;
import com.efileflow.efileflow.repository.GovernmentFileRepository;
import com.efileflow.efileflow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class FileWorkflowTest {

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

    private GovernmentFile createFile(User createdBy, FileStatus status) {
        GovernmentFile file = new GovernmentFile();
        file.setTrackingId("EF-2026-00001");
        file.setSubject("Leave request");
        file.setDescription("Details");
        file.setStatus(status);
        file.setCreatedBy(createdBy);
        return file;
    }

    private void givenUserAndFile(User user, GovernmentFile file) {
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
        when(fileRepository.findById(1L)).thenReturn(Optional.of(file));
    }

    private void givenSaveReturnsSameFile() {
        when(fileRepository.save(any(GovernmentFile.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private FileHistory capturedHistory() {
        ArgumentCaptor<FileHistory> captor = ArgumentCaptor.forClass(FileHistory.class);
        verify(historyRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void claimAssignsOfficerAndMovesFileToUnderReview() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.SUBMITTED);
        givenUserAndFile(officer, file);
        givenSaveReturnsSameFile();

        FileResponse response = fileService.claimFile(1L, "officer1");

        assertEquals(FileStatus.UNDER_REVIEW, response.status());
        assertEquals("officer1", response.assignedOfficer());
        FileHistory history = capturedHistory();
        assertEquals(FileAction.CLAIMED, history.getAction());
        assertEquals(FileStatus.SUBMITTED, history.getPreviousStatus());
        assertEquals(FileStatus.UNDER_REVIEW, history.getNewStatus());
    }

    @Test
    void clerkCannotClaimFile() {
        User clerk = createUser("clerk1", Role.CLERK);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));

        assertThrows(AccessDeniedException.class, () -> fileService.claimFile(1L, "clerk1"));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void alreadyClaimedFileCannotBeClaimedAgain() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer2", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.UNDER_REVIEW);
        givenUserAndFile(officer, file);

        assertThrows(InvalidWorkflowException.class, () -> fileService.claimFile(1L, "officer2"));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void assignedOfficerCanApprove() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.UNDER_REVIEW);
        file.setAssignedOfficer(officer);
        givenUserAndFile(officer, file);
        givenSaveReturnsSameFile();

        FileResponse response = fileService.approveFile(1L, "officer1", null);

        assertEquals(FileStatus.APPROVED, response.status());
        assertEquals(FileAction.APPROVED, capturedHistory().getAction());
    }

    @Test
    void otherOfficerCannotApprove() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer1 = createUser("officer1", Role.OFFICER);
        User officer2 = createUser("officer2", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.UNDER_REVIEW);
        file.setAssignedOfficer(officer1);
        givenUserAndFile(officer2, file);

        assertThrows(AccessDeniedException.class, () -> fileService.approveFile(1L, "officer2", null));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void rejectWithoutRemarksIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> fileService.rejectFile(1L, "officer1", null));
        assertThrows(IllegalArgumentException.class, () -> fileService.rejectFile(1L, "officer1", "   "));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void rejectWithRemarksStoresRemarksInHistory() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.UNDER_REVIEW);
        file.setAssignedOfficer(officer);
        givenUserAndFile(officer, file);
        givenSaveReturnsSameFile();

        FileResponse response = fileService.rejectFile(1L, "officer1", "Documents are incomplete");

        assertEquals(FileStatus.REJECTED, response.status());
        FileHistory history = capturedHistory();
        assertEquals(FileAction.REJECTED, history.getAction());
        assertEquals("Documents are incomplete", history.getRemarks());
    }

    @Test
    void returnWithoutRemarksIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> fileService.returnFile(1L, "officer1", ""));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void returnMovesFileToReturnedStatus() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.UNDER_REVIEW);
        file.setAssignedOfficer(officer);
        givenUserAndFile(officer, file);
        givenSaveReturnsSameFile();

        FileResponse response = fileService.returnFile(1L, "officer1", "Please attach the form");

        assertEquals(FileStatus.RETURNED, response.status());
        FileHistory history = capturedHistory();
        assertEquals(FileAction.RETURNED, history.getAction());
        assertEquals(FileStatus.UNDER_REVIEW, history.getPreviousStatus());
    }

    @Test
    void rejectedFileCannotBeApproved() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.REJECTED);
        file.setAssignedOfficer(officer);
        givenUserAndFile(officer, file);

        assertThrows(InvalidWorkflowException.class, () -> fileService.approveFile(1L, "officer1", null));
        verify(fileRepository, never()).save(any(GovernmentFile.class));
    }

    @Test
    void clerkCanResubmitReturnedFile() {
        User clerk = createUser("clerk1", Role.CLERK);
        User officer = createUser("officer1", Role.OFFICER);
        GovernmentFile file = createFile(clerk, FileStatus.RETURNED);
        file.setAssignedOfficer(officer);
        givenUserAndFile(clerk, file);
        givenSaveReturnsSameFile();

        FileResponse response = fileService.resubmitFile(1L, "clerk1",
                new ResubmitRequest("Leave request (corrected)", "Updated details"));

        assertEquals(FileStatus.SUBMITTED, response.status());
        assertEquals("Leave request (corrected)", response.subject());
        assertNull(response.assignedOfficer());
        FileHistory history = capturedHistory();
        assertEquals(FileAction.RESUBMITTED, history.getAction());
        assertEquals(FileStatus.RETURNED, history.getPreviousStatus());
    }

    @Test
    void clerkCannotResubmitSomeoneElsesFile() {
        User owner = createUser("clerk1", Role.CLERK);
        User otherClerk = createUser("clerk2", Role.CLERK);
        GovernmentFile file = createFile(owner, FileStatus.RETURNED);
        givenUserAndFile(otherClerk, file);

        assertThrows(AccessDeniedException.class,
                () -> fileService.resubmitFile(1L, "clerk2", new ResubmitRequest("Subject", "Details")));
    }

    @Test
    void fileThatWasNotReturnedCannotBeResubmitted() {
        User clerk = createUser("clerk1", Role.CLERK);
        GovernmentFile file = createFile(clerk, FileStatus.SUBMITTED);
        givenUserAndFile(clerk, file);

        assertThrows(InvalidWorkflowException.class,
                () -> fileService.resubmitFile(1L, "clerk1", new ResubmitRequest("Subject", "Details")));
    }
}