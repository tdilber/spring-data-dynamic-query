package com.beyt.jdq.jpa.testenv.entity.update;

import jakarta.persistence.*;

/**
 * Entity whose identifier is mapped on the getter (property access) instead of the field.
 */
@Entity
@Table(name = "property_access_note")
public class PropertyAccessNote {
    private Long id;
    private String text;

    public PropertyAccessNote() {
    }

    public PropertyAccessNote(String text) {
        this.text = text;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
