/**
 * Resource.java
 */
package org.iudigital.emergencies;

import java.util.concurrent.atomic.AtomicReference;

public class Resource {

    private final int id;
    private final ResourceType type;
    private final String name;
    private final AtomicReference<ResourceStatus> status = new AtomicReference<>(ResourceStatus.AVAILABLE);

    public Resource(int id, ResourceType type, String name) {
        this.id = id;
        this.type = type;
        this.name = name;
    }

    /**
     * Método encargado de retornar el valor del atributo id
     *
     * @return El id asociado a la clase
     */
    public int getId() {
        return id;
    }

    /**
     * Método encargado de retornar el valor del atributo type
     *
     * @return El type asociado a la clase
     */
    public ResourceType getType() {
        return type;
    }

    /**
     * Método encargado de retornar el valor del atributo name
     *
     * @return El name asociado a la clase
     */
    public String getName() {
        return name;
    }

    /**
     * Método encargado de retornar el valor del atributo status
     *
     * @return El status asociado a la clase
     */
    public ResourceStatus getStatus() {
        return status.get();
    }

    public void setStatus(ResourceStatus newStatus) {
        status.set(newStatus);
    }

    public boolean trySetStatus(ResourceStatus expectedStatus, ResourceStatus newStatus) {
        return status.compareAndSet(expectedStatus, newStatus);
    }

    @Override
    public String toString() {
        return "Resource{" +
                "id=" + id +
                ", type=" + type +
                ", name='" + name + '\'' +
                ", status=" + status +
                '}';
    }
}
