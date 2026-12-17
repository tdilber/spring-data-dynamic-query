package com.beyt.jdq.jpa.query;

import com.beyt.jdq.core.model.annotation.JdqField;
import com.beyt.jdq.core.model.annotation.JdqModel;
import com.beyt.jdq.core.model.annotation.JdqSubModel;

import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.EntityType;
import org.hibernate.Hibernate;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeansException;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.*;

/**
 * Applies a {@code @JdqModel} annotated object to the entities it describes (partial update: only the non null
 * values of the model are written).
 * <p>
 * The main entity is loaded by its id. Related entities are reached by walking the relations of that loaded entity,
 * so a related entity is only updated when it really belongs to the main entity; an id in the model that points to
 * somebody else's row is rejected. The values are set on managed entities and written by the persistence context,
 * which means optimistic locking ({@code @Version}), lifecycle callbacks and auditing work as for any other JPA
 * update, and entities already loaded in the same transaction see the new values.
 */
public class JdqModelUpdater {
    
    private final EntityManager entityManager;
    
    public JdqModelUpdater(EntityManager entityManager) {
        this.entityManager = entityManager;
    }
    
    /**
     * Updates entities based on JdqModel annotated object
     * @param jdqModel The annotated model containing update data
     * @param domainClass The main entity class
     * @throws IllegalArgumentException if jdqModel is not annotated with @JdqModel or main entity ID is missing
     */
    public void update(Object jdqModel, Class<?> domainClass) {
        if (jdqModel == null) {
            throw new IllegalArgumentException("JdqModel cannot be null");
        }
        
        Class<?> jdqModelClass = jdqModel.getClass();
        if (!jdqModelClass.isAnnotationPresent(JdqModel.class)) {
            throw new IllegalArgumentException("Object must be annotated with @JdqModel");
        }
        
        // Parse the model and perform updates
        UpdateContext context = new UpdateContext(jdqModel, domainClass);
        processModel(context);
        
        // Validate main entity has ID
        if (context.mainEntityId == null) {
            throw new IllegalArgumentException("Main entity ID is required for update operation");
        }
        
        Object mainEntity = findMainEntity(context);
        applyValues(mainEntity, context.mainEntityUpdates);

        for (JoinedEntityUpdate joinedUpdate : context.joinedEntityUpdates) {
            // A related entity is only updated when the model carries its id and at least one value for it
            if (joinedUpdate.entityId == null || joinedUpdate.updates.isEmpty()) {
                continue;
            }
            applyValues(findRelatedEntity(mainEntity, joinedUpdate, context), joinedUpdate.updates);
        }

        entityManager.flush();
    }

    private Object findMainEntity(UpdateContext context) {
        EntityType<?> entityType = entityManager.getMetamodel().entity(context.domainClass);
        if (!entityType.hasSingleIdAttribute()) {
            throw new IllegalArgumentException("Update needs an entity with a single identifier attribute: " + context.domainClass.getName());
        }

        Object entity = entityManager.find(context.domainClass, convert(context.mainEntityId, entityType.getIdType().getJavaType()));
        if (entity == null) {
            throw new IllegalArgumentException("No entity found with ID: " + context.mainEntityId);
        }
        return Hibernate.unproxy(entity);
    }

    /**
     * Walks the relation path starting at the loaded main entity. At every step only the related entities whose id
     * matches the id given in the model (when one is given for that step) are kept. What remains at the end is the
     * entity to update; nothing remains when the id in the model does not belong to the main entity.
     */
    private Object findRelatedEntity(Object mainEntity, JoinedEntityUpdate joinedUpdate, UpdateContext context) {
        List<Object> candidates = Collections.singletonList(mainEntity);
        StringBuilder walkedPath = new StringBuilder();

        for (String relation : joinedUpdate.relationPath.split("\\.")) {
            walkedPath.append(walkedPath.length() == 0 ? "" : ".").append(relation);
            JoinedEntityUpdate step = context.joinedEntityMap.get(walkedPath.toString());
            Object expectedId = step == null ? null : step.entityId;

            List<Object> next = new ArrayList<>();
            for (Object candidate : candidates) {
                Object related = readAttribute(candidate, relation);
                if (related instanceof Collection) {
                    for (Object element : (Collection<?>) related) {
                        addIfIdMatches(next, element, expectedId);
                    }
                } else if (related != null) {
                    addIfIdMatches(next, related, expectedId);
                }
            }
            candidates = next;
        }

        if (candidates.isEmpty()) {
            throw new IllegalArgumentException(joinedUpdate.entityClass.getSimpleName() + " with ID " + joinedUpdate.entityId
                    + " is not related to " + context.domainClass.getSimpleName() + " with ID " + context.mainEntityId
                    + " through '" + joinedUpdate.relationPath + "'");
        }
        return candidates.get(0);
    }

    private void addIfIdMatches(List<Object> target, Object related, Object expectedId) {
        Object entity = Hibernate.unproxy(related);
        if (expectedId != null) {
            Object actualId = entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
            if (actualId == null || !actualId.equals(convert(expectedId, actualId.getClass()))) {
                return;
            }
        }
        for (Object existing : target) {
            if (existing == entity) {
                return;
            }
        }
        target.add(entity);
    }

    private void applyValues(Object entity, Map<String, Object> values) {
        if (values.isEmpty()) {
            return;
        }

        EntityType<?> entityType = entityManager.getMetamodel().entity(entity.getClass());
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            // fails with IllegalArgumentException when the name is not a persistent attribute of the entity
            entityType.getAttribute(entry.getKey());
            writeAttribute(entity, entry.getKey(), entry.getValue());
        }
    }

    private static Object readAttribute(Object entity, String name) {
        try {
            BeanWrapper bean = PropertyAccessorFactory.forBeanPropertyAccess(entity);
            if (bean.isReadableProperty(name)) {
                return bean.getPropertyValue(name);
            }
            return PropertyAccessorFactory.forDirectFieldAccess(entity).getPropertyValue(name);
        } catch (BeansException e) {
            throw new IllegalArgumentException("Can not read '" + name + "' of " + entity.getClass().getName(), e);
        }
    }

    /**
     * Uses the setter when the entity has one (so entity logic and bytecode enhanced dirty tracking keep working)
     * and falls back to the field.
     */
    private static void writeAttribute(Object entity, String name, Object value) {
        try {
            BeanWrapper bean = PropertyAccessorFactory.forBeanPropertyAccess(entity);
            if (bean.isWritableProperty(name)) {
                bean.setPropertyValue(name, value);
            } else {
                PropertyAccessorFactory.forDirectFieldAccess(entity).setPropertyValue(name, value);
            }
        } catch (BeansException e) {
            throw new IllegalArgumentException("Can not set '" + name + "' of " + entity.getClass().getName() + ": " + e.getMessage(), e);
        }
    }

    private static Object convert(Object value, Class<?> targetType) {
        if (value == null || targetType == null) {
            return value;
        }
        Class<?> type = ClassUtils.resolvePrimitiveIfNecessary(targetType);
        if (type.isInstance(value)) {
            return value;
        }
        ConversionService conversionService = DefaultConversionService.getSharedInstance();
        return conversionService.canConvert(value.getClass(), type) ? conversionService.convert(value, type) : value;
    }
    
    private void processModel(UpdateContext context) {
        processModelFields(context.jdqModel, context.jdqModelClass, context, "");
    }
    
    private void processModelFields(Object modelInstance, Class<?> modelClass, UpdateContext context, String pathPrefix) {
        // Check if it's a record
        if (modelClass.isRecord()) {
            processRecordComponents(modelInstance, modelClass, context, pathPrefix);
        } else {
            processClassFields(modelInstance, modelClass, context, pathPrefix);
        }
    }
    
    private void processRecordComponents(Object recordInstance, Class<?> recordClass, UpdateContext context, String pathPrefix) {
        RecordComponent[] components = recordClass.getRecordComponents();
        for (RecordComponent component : components) {
            try {
                Object value = component.getAccessor().invoke(recordInstance);
                if (value == null) {
                    continue; // Skip null values
                }
                
                JdqField jdqField = component.getAnnotation(JdqField.class);
                JdqSubModel jdqSubModel = component.getAnnotation(JdqSubModel.class);
                
                if (jdqField != null) {
                    String fieldPath = jdqField.value();
                    processFieldValue(fieldPath, value, context, pathPrefix);
                } else if (jdqSubModel != null) {
                    String subModelPath = jdqSubModel.value();
                    String newPrefix = pathPrefix.isEmpty() ? subModelPath : 
                                      (subModelPath.isEmpty() ? pathPrefix : pathPrefix + "." + subModelPath);
                    Class<?> componentType = component.getType();
                    if (componentType.isRecord() || componentType.isAnnotationPresent(JdqModel.class)) {
                        processModelFields(value, componentType, context, newPrefix);
                    }
                }
            } catch (Exception e) {
                throw new RuntimeException("Failed to process record component: " + component.getName(), e);
            }
        }
    }
    
    private void processClassFields(Object modelInstance, Class<?> modelClass, UpdateContext context, String pathPrefix) {
        Field[] fields = getAllFields(modelClass);
        for (Field field : fields) {
            field.setAccessible(true);
            try {
                Object value = field.get(modelInstance);
                if (value == null) {
                    continue; // Skip null values
                }
                
                JdqField jdqField = field.getAnnotation(JdqField.class);
                JdqSubModel jdqSubModel = field.getAnnotation(JdqSubModel.class);
                
                if (jdqField != null) {
                    String fieldPath = jdqField.value();
                    processFieldValue(fieldPath, value, context, pathPrefix);
                } else if (jdqSubModel != null) {
                    String subModelPath = jdqSubModel.value();
                    String newPrefix = pathPrefix.isEmpty() ? subModelPath : 
                                      (subModelPath.isEmpty() ? pathPrefix : pathPrefix + "." + subModelPath);
                    processModelFields(value, field.getType(), context, newPrefix);
                }
            } catch (Exception e) {
                throw new RuntimeException("Failed to process field: " + field.getName(), e);
            }
        }
    }
    
    private void processFieldValue(String fieldPath, Object value, UpdateContext context, String pathPrefix) {
        // Handle empty fieldPath (can occur with records when @JdqField is not used properly)
        if (fieldPath == null || fieldPath.trim().isEmpty()) {
            return;
        }
        
        String fullPath = pathPrefix.isEmpty() ? fieldPath : 
                         (fieldPath.startsWith(pathPrefix) ? fieldPath : pathPrefix + "." + fieldPath);
        
        // Parse the path to determine entity and field
        String[] pathParts = fullPath.split("\\.");
        
        if (pathParts.length == 1) {
            // Main entity field
            String fieldName = pathParts[0];
            if (isIdField(context.domainClass, fieldName)) {
                context.mainEntityId = value;
            } else {
                context.addMainEntityUpdate(fieldName, value);
            }
        } else {
            // Joined entity field
            String relationPath = String.join(".", Arrays.copyOfRange(pathParts, 0, pathParts.length - 1));
            String fieldName = pathParts[pathParts.length - 1];
            
            Class<?> relatedEntityClass = getRelatedEntityClass(context.domainClass, relationPath);
            if (relatedEntityClass != null) {
                if (isIdField(relatedEntityClass, fieldName)) {
                    context.addJoinedEntityId(relationPath, relatedEntityClass, value);
                } else {
                    context.addJoinedEntityUpdate(relationPath, relatedEntityClass, fieldName, value);
                }
            }
        }
    }
    
    /**
     * Check if a field name corresponds to an ID field in the entity.
     * This works for both regular classes (checks @Id annotation) and any field name that is "id".
     */
    private boolean isIdField(Class<?> entityClass, String fieldName) {
        // Common convention: if field name is "id", treat it as ID field
        if ("id".equalsIgnoreCase(fieldName)) {
            return true;
        }

        // Otherwise ask the JPA metamodel: it knows the identifier however it is mapped (field, getter, superclass)
        try {
            EntityType<?> entityType = entityManager.getMetamodel().entity(entityClass);
            return entityType.hasSingleIdAttribute()
                    && entityType.getId(entityType.getIdType().getJavaType()).getName().equals(fieldName);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private Field findField(Class<?> clazz, String fieldName) {
        Class<?> current = clazz;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
    
    private Field[] getAllFields(Class<?> clazz) {
        List<Field> fields = new ArrayList<>();
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            fields.addAll(Arrays.asList(current.getDeclaredFields()));
            current = current.getSuperclass();
        }
        return fields.toArray(new Field[0]);
    }
    
    private Class<?> getRelatedEntityClass(Class<?> entityClass, String relationPath) {
        try {
            String[] parts = relationPath.split("\\.");
            Class<?> currentClass = entityClass;
            
            for (String part : parts) {
                Field field = findField(currentClass, part);
                if (field == null) {
                    return null;
                }
                
                Type genericType = field.getGenericType();
                if (genericType instanceof ParameterizedType) {
                    // Handle collections (List, Set, etc.)
                    ParameterizedType paramType = (ParameterizedType) genericType;
                    currentClass = (Class<?>) paramType.getActualTypeArguments()[0];
                } else {
                    currentClass = field.getType();
                }
            }
            
            // Verify it's an entity
            if (currentClass.getAnnotation(jakarta.persistence.Entity.class) != null) {
                return currentClass;
            }
        } catch (Exception e) {
            // Ignore and return null
        }
        return null;
    }
    
    /**
     * Context class to hold update information
     */
    private static class UpdateContext {
        final Object jdqModel;
        final Class<?> jdqModelClass;
        final Class<?> domainClass;
        Object mainEntityId;
        final Map<String, Object> mainEntityUpdates = new LinkedHashMap<>();
        final List<JoinedEntityUpdate> joinedEntityUpdates = new ArrayList<>();
        final Map<String, JoinedEntityUpdate> joinedEntityMap = new HashMap<>();
        
        UpdateContext(Object jdqModel, Class<?> domainClass) {
            this.jdqModel = jdqModel;
            this.jdqModelClass = jdqModel.getClass();
            this.domainClass = domainClass;
        }
        
        void addMainEntityUpdate(String fieldName, Object value) {
            mainEntityUpdates.put(fieldName, value);
        }
        
        void addJoinedEntityId(String relationPath, Class<?> entityClass, Object idValue) {
            JoinedEntityUpdate update = joinedEntityMap.computeIfAbsent(
                relationPath, 
                k -> {
                    JoinedEntityUpdate jeu = new JoinedEntityUpdate(relationPath, entityClass);
                    joinedEntityUpdates.add(jeu);
                    return jeu;
                }
            );
            update.entityId = idValue;
        }
        
        void addJoinedEntityUpdate(String relationPath, Class<?> entityClass, String fieldName, Object value) {
            JoinedEntityUpdate update = joinedEntityMap.computeIfAbsent(
                relationPath, 
                k -> {
                    JoinedEntityUpdate jeu = new JoinedEntityUpdate(relationPath, entityClass);
                    joinedEntityUpdates.add(jeu);
                    return jeu;
                }
            );
            update.updates.put(fieldName, value);
        }
    }
    
    /**
     * Represents an update to a joined entity
     */
    private static class JoinedEntityUpdate {
        final String relationPath;
        final Class<?> entityClass;
        Object entityId;
        final Map<String, Object> updates = new LinkedHashMap<>();
        
        JoinedEntityUpdate(String relationPath, Class<?> entityClass) {
            this.relationPath = relationPath;
            this.entityClass = entityClass;
        }
    }
}

