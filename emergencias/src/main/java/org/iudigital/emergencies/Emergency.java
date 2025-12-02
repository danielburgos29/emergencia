/**
 * Emergency.java
 */
package org.iudigital.emergencies;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class Emergency implements Comparable<Emergency>{

    private final int id;
    private final EmergencySeverity severity;
    private final String location;
    private final String description;
    private final LocalDateTime createdAt;
    private volatile EmergencyStatus status;
    private volatile int assignedAmbulanced = -1;
    private volatile int assignedMedicalTeam = -1;

    private final AtomicInteger waitTimeBonus = new AtomicInteger(0);

    public Emergency(int id, EmergencySeverity severity, String location, String description) {
        this.id = id;
        this.severity = severity;
        this.location = location;
        this.description = description;
        this.createdAt = LocalDateTime.now();
        this.status = EmergencyStatus.RECEIVED;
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
     * Método encargado de retornar el valor del atributo location
     *
     * @return El location asociado a la clase
     */
    public String getLocation() {
        return location;
    }

    /**
     * Método encargado de retornar el valor del atributo severity
     *
     * @return El severity asociado a la clase
     */
    public EmergencySeverity getSeverity() {
        return severity;
    }

    /**
     * Método encargado de retornar el valor del atributo description
     *
     * @return El description asociado a la clase
     */
    public String getDescription() {
        return description;
    }

    /**
     * Método encargado de retornar el valor del atributo createdAt
     *
     * @return El createdAt asociado a la clase
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Método encargado de retornar el valor del atributo status
     *
     * @return El status asociado a la clase
     */
    public EmergencyStatus getStatus() {
        return status;
    }

    /**
     * Método encargado de retornar el valor del atributo assignedAmbulanced
     *
     * @return El assignedAmbulanced asociado a la clase
     */
    public int getAssignedAmbulanced() {
        return assignedAmbulanced;
    }

    /**
     * Método encargado de retornar el valor del atributo assignedMedicalTeam
     *
     * @return El assignedMedicalTeam asociado a la clase
     */
    public int getAssignedMedicalTeam() {
        return assignedMedicalTeam;
    }

    public void setStatus(EmergencyStatus status) {
        this.status = status;
    }

    public void assignResources(int ambulanceId, int medicalTeamId) {
        this.assignedAmbulanced = ambulanceId;
        this.assignedMedicalTeam = medicalTeamId;
    }

    public void incrementWaitTime() {
        waitTimeBonus.addAndGet(10);
    }

    public long getElapsedTimeInMinutes() {
        return ChronoUnit.MINUTES.between(createdAt, LocalDateTime.now());
    }

    public int getTotalPriority() {
        return severity.getPriority() + waitTimeBonus.get();
    }


    @Override
    public int compareTo(Emergency other) {
        int priorityComparison = Integer.compare(other.getTotalPriority(), this.getTotalPriority());
        if (priorityComparison != 0) {
            return priorityComparison;
        }
        return this.createdAt.compareTo(other.createdAt);
    }

    @Override
    public String toString() {
        return "Emergency{" +
                "id=" + id +
                ", severity=" + severity +
                ", location='" + location + '\'' +
                ", description='" + description + '\'' +
                ", createdAt=" + createdAt +
                ", status=" + status +
                ", priority=" + getTotalPriority() +
                ", elapsedTime=" + getElapsedTimeInMinutes() + "min" +
                '}';
    }
}
