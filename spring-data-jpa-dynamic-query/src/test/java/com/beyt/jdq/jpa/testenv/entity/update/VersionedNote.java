package com.beyt.jdq.jpa.testenv.entity.update;

import jakarta.persistence.*;

/**
 * Entity with optimistic locking and a lifecycle callback, used to check that update(...) honours both.
 */
@Entity
@Table(name = "versioned_note")
public class VersionedNote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String text;

    @Version
    private Long version;

    private int updateCount;

    public VersionedNote() {
    }

    public VersionedNote(String text) {
        this.text = text;
    }

    @PreUpdate
    void countUpdate() {
        updateCount++;
    }

    public Long getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Long getVersion() {
        return version;
    }

    public int getUpdateCount() {
        return updateCount;
    }
}
