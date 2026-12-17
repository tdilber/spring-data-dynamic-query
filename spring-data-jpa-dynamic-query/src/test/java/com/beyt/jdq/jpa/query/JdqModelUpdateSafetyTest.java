package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.annotation.JdqField;
import com.beyt.jdq.core.model.annotation.JdqModel;
import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.testenv.entity.authorization.Role;
import com.beyt.jdq.jpa.testenv.entity.update.PropertyAccessNote;
import com.beyt.jdq.jpa.testenv.entity.update.VersionedNote;
import com.beyt.jdq.jpa.testenv.repository.PropertyAccessNoteRepository;
import com.beyt.jdq.jpa.testenv.repository.VersionedNoteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * update(jdqModel) must only touch rows that belong to the main entity and must behave like a normal JPA update
 * (optimistic locking, lifecycle callbacks, no stale managed entities).
 * <p>
 * Test data: admin user N has role N, role N has role authorization N, which points to authorization N.
 */
@SpringBootTest(classes = TestApplication.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class JdqModelUpdateSafetyTest extends BaseTestInstance {

    @Autowired
    private VersionedNoteRepository versionedNoteRepository;

    @Autowired
    private PropertyAccessNoteRepository propertyAccessNoteRepository;

    @Test
    void roleOfAnotherAdminIsNotUpdated() {
        // role 2 belongs to admin 2, the model claims it under admin 1
        assertRejected(() -> adminUserRepository.update(new AdminRoleModel(1L, 2L, "hijacked")), "not related");

        assertEquals("role2", roleRepository.findById(2L).orElseThrow().getName());
    }

    @Test
    void unknownRelatedIdIsRejected() {
        assertRejected(() -> adminUserRepository.update(new AdminRoleModel(1L, 9999L, "ghost")), "not related");
    }

    @Test
    void entityBehindSeveralJoinsMustBelongToTheMainEntity() {
        // authorization 2 is reachable from admin 2 only
        assertRejected(() -> adminUserRepository.update(new AdminAuthorizationModel(1L, 2L, "hijacked")), "not related");

        assertEquals("auth2", authorizationRepository.findById(2L).orElseThrow().getName());
    }

    @Test
    @Transactional
    void entityBehindSeveralJoinsIsUpdatedWhenItBelongsToTheMainEntity() {
        adminUserRepository.update(new AdminAuthorizationModel(1L, 1L, "renamed"));
        entityManager.flush();
        entityManager.clear();

        assertEquals("renamed", authorizationRepository.findById(1L).orElseThrow().getName());
    }

    @Test
    void versionAndLifecycleCallbacksAreHonoured() {
        VersionedNote note = versionedNoteRepository.save(new VersionedNote("first"));
        assertEquals(0L, note.getVersion());

        versionedNoteRepository.update(new NoteModel(note.getId(), "second"));

        VersionedNote reloaded = versionedNoteRepository.findById(note.getId()).orElseThrow();
        assertEquals("second", reloaded.getText());
        assertEquals(1L, reloaded.getVersion(), "the version column must be incremented");
        assertEquals(1, reloaded.getUpdateCount(), "@PreUpdate must be called");
    }

    @Test
    @Transactional
    void managedEntityInTheSameTransactionSeesTheUpdate() {
        Role managed = roleRepository.findById(4L).orElseThrow();

        roleRepository.update(new RoleModel(4L, "renamed in the same transaction"));

        assertEquals("renamed in the same transaction", managed.getName());
    }

    /**
     * The update must be limited to the given id, however the identifier is mapped.
     */
    @Test
    void entityWithIdOnTheGetterUpdatesOnlyTheGivenRow() {
        PropertyAccessNote first = propertyAccessNoteRepository.save(new PropertyAccessNote("first"));
        PropertyAccessNote second = propertyAccessNoteRepository.save(new PropertyAccessNote("second"));

        propertyAccessNoteRepository.update(new NoteModel(first.getId(), "changed"));

        assertEquals("changed", propertyAccessNoteRepository.findById(first.getId()).orElseThrow().getText());
        assertEquals("second", propertyAccessNoteRepository.findById(second.getId()).orElseThrow().getText());
    }

    private static void assertRejected(Executable executable, String expectedMessagePart) {
        Throwable thrown = assertThrows(Throwable.class, executable);
        for (Throwable current = thrown; current != null; current = current.getCause()) {
            if (current.getMessage() != null && current.getMessage().contains(expectedMessagePart)) {
                return;
            }
        }
        fail("Expected an exception whose message contains '" + expectedMessagePart + "' but got: " + thrown);
    }

    @JdqModel
    public record AdminRoleModel(@JdqField("id") Long adminId,
                                 @JdqField("roles.id") Long roleId,
                                 @JdqField("roles.name") String roleName) {
    }

    @JdqModel
    public record AdminAuthorizationModel(@JdqField("id") Long adminId,
                                          @JdqField("roles.roleAuthorizations.authorization.id") Long authorizationId,
                                          @JdqField("roles.roleAuthorizations.authorization.name") String authorizationName) {
    }

    @JdqModel
    public record RoleModel(@JdqField("id") Long id,
                            @JdqField("name") String name) {
    }

    @JdqModel
    public record NoteModel(@JdqField("id") Long id,
                            @JdqField("text") String text) {
    }
}
