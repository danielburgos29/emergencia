/**
 * EmergencyManagementSystem.java
 */
package org.iudigital.emergencies;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class EmergencyManagementSystem {

    private static final int NUM_OPERATORS = 3;
    private static final int NUM_DISPATCHERS = 2;
    private static final int NUM_AMBULANCES = 5;
    private static final int NUM_MEDICAL_TEAMS = 7;

    private final AtomicInteger emergencyIdCounter = new AtomicInteger(1);
    private final AtomicInteger totalEmergencies = new AtomicInteger(0);
    private final AtomicInteger completedEmergencies = new AtomicInteger(0);

    // Tread-safe
    private final BlockingQueue<Emergency> incomingCalls = new LinkedBlockingQueue<>();
    private final PriorityBlockingQueue<Emergency> prioritizedCalls = new PriorityBlockingQueue<>();
    private final ConcurrentHashMap<Integer, Resource> resources = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Emergency> activeEmergencies = new ConcurrentHashMap<>();

    private final ExecutorService operatorPool;
    private final ExecutorService dispatcherPool;
    private final ScheduledExecutorService monitoringService;

    private volatile boolean autoSimulationEnabled = false;
    private Thread simulatorThread;

    public EmergencyManagementSystem() {
        this.operatorPool = Executors.newFixedThreadPool(NUM_OPERATORS);
        this.dispatcherPool = Executors.newFixedThreadPool(NUM_DISPATCHERS);
        this.monitoringService = Executors.newScheduledThreadPool(1);
        initializeResources();
    }

    private void initializeResources() {
        for (int i = 0; i <= NUM_AMBULANCES; i++) {
            resources.put(i, new Resource(i, ResourceType.AMBULANCE, "Ambulancia" + i));
        }

        for (int i = NUM_AMBULANCES; i <= NUM_AMBULANCES + NUM_MEDICAL_TEAMS; i++) {
            resources.put(i, new Resource(i, ResourceType.MEDICAL_TEAM, "Equipo Médico " + (i - NUM_AMBULANCES)));
        }
    }

    public void start() {
        for (int i = 0; i < NUM_OPERATORS; i++) {
            operatorPool.submit(new EmergencyOperator(i + 1));
        }

        for (int i = 0; i < NUM_DISPATCHERS; i++) {
            operatorPool.submit(new EmergencyDispatcher(i + 1));
        }

        monitoringService.scheduleAtFixedRate(this::displaySystemStatus, 0, 5, TimeUnit.SECONDS);

        startUserInterface();
    }

    private void startUserInterface() {

        Thread uiThread = new Thread(() -> {
            Scanner scanner = new Scanner(System.in);

            System.out.println("\n=== SISTEMA DE GESTIÓN DE EMERGENCIAS ===");
            System.out.println("Comandos disponibles:");
            System.out.println("1 - Reportar nueva emergencia manualmente");
            System.out.println("2 - Activar/Desactivar simulación automática");
            System.out.println("3 - Ver estado del sistema");
            System.out.println("exit - Salir del sistema");
            System.out.println("========================================\n");

            while (!Thread.currentThread().isInterrupted()) {
                try {
                    System.out.print("Ingrese comando: ");
                    String input = scanner.nextLine().trim();

                    switch (input) {
                        case "1":
                            reportManualEmergency(scanner);
                            break;
                        case "2":
                            toggleAutoSimulation();
                            break;
                        case "3":
                            displaySystemStatus();
                            break;
                        case "exit":
                            shutdown();
                            return;
                        default:
                            System.out.println("Comando no reconocido. Use 1, 2, 3 o 'exit'");
                    }
                } catch (Exception e) {
                    System.out.println("Error: " + e.getMessage());
                }
            }
        });

        uiThread.setDaemon(false);
        uiThread.start();
    }

    private void reportManualEmergency(Scanner scanner) {
        try {
            System.out.println("\n=== REPORTAR NUEVA EMERGENCIA ===");

            // Solicitar ubicación
            System.out.print("Ubicación: ");
            String location = scanner.nextLine().trim();

            // Solicitar descripción
            System.out.print("Descripción del incidente: ");
            String description = scanner.nextLine().trim();

            // Solicitar severidad
            System.out.println("Severidad:");
            System.out.println("1 - CRÍTICA (riesgo inmediato de vida)");
            System.out.println("2 - GRAVE (potencialmente mortal)");
            System.out.println("3 - MODERADA (requiere atención médica)");
            System.out.println("4 - MENOR (no urgente)");
            System.out.print("Seleccione severidad (1-4): ");

            int severityChoice = Integer.parseInt(scanner.nextLine().trim());
            EmergencySeverity severity;

            switch (severityChoice) {
                case 1: severity = EmergencySeverity.CRITICAL; break;
                case 2: severity = EmergencySeverity.SERIOUS; break;
                case 3: severity = EmergencySeverity.MODERATE; break;
                case 4: severity = EmergencySeverity.MINOR; break;
                default:
                    System.out.println("Opción inválida. Asignando severidad MODERADA por defecto.");
                    severity = EmergencySeverity.MODERATE;
            }

            // Crear y agregar la emergencia
            Emergency emergency = new Emergency(
                    emergencyIdCounter.getAndIncrement(),
                    severity,
                    location,
                    description
            );

            incomingCalls.put(emergency);
            totalEmergencies.incrementAndGet();

            System.out.println("✓ Emergencia reportada exitosamente:");
            System.out.println("  ID: " + emergency.getId());
            System.out.println("  Severidad: " + emergency.getSeverity());
            System.out.println("  Ubicación: " + emergency.getLocation());
            System.out.println("  Descripción: " + emergency.getDescription());
            System.out.println("================================\n");

            log("Nueva emergencia MANUAL recibida: " + emergency);

        } catch (NumberFormatException e) {
            System.out.println("Error: Debe ingresar un número válido para la severidad.");
        } catch (Exception e) {
            System.out.println("Error al reportar emergencia: " + e.getMessage());
        }
    }

    private void toggleAutoSimulation() {
        if (autoSimulationEnabled) {
            stopEmergencySimulator();
            System.out.println("✓ Simulación automática DESACTIVADA");
        } else {
            startEmergencySimulator();
            System.out.println("✓ Simulación automática ACTIVADA");
        }
    }

    private void displaySystemStatus() {
        System.out.println("\n=================== ESTADO DEL SISTEMA DE EMERGENCIAS ===================");
        System.out.println("Hora actual: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        System.out.println("Simulación automática: " + (autoSimulationEnabled ? "ACTIVADA" : "DESACTIVADA"));
        System.out.println("Total emergencias recibidas: " + totalEmergencies.get());
        System.out.println("Emergencias completadas: " + completedEmergencies.get());
        System.out.println("Emergencias en cola de priorización: " + prioritizedCalls.size());
        System.out.println("Emergencias activas: " + activeEmergencies.size());

        System.out.println("\nESTADO DE RECURSOS:");
        Map<ResourceStatus, Integer> ambulanceStatusCount = new HashMap<>();
        Map<ResourceStatus, Integer> teamStatusCount = new HashMap<>();

        for (Resource resource : resources.values()) {
            if (resource.getType() == ResourceType.AMBULANCE) {
                ambulanceStatusCount.put(resource.getStatus(),
                        ambulanceStatusCount.getOrDefault(resource.getStatus(), 0) + 1);
            } else {
                teamStatusCount.put(resource.getStatus(),
                        teamStatusCount.getOrDefault(resource.getStatus(), 0) + 1);
            }
        }

        System.out.println("Ambulancias - Disponibles: " +
                ambulanceStatusCount.getOrDefault(ResourceStatus.AVAILABLE, 0) +
                ", En camino: " +
                ambulanceStatusCount.getOrDefault(ResourceStatus.EN_ROUTE, 0) +
                ", Ocupadas: " +
                ambulanceStatusCount.getOrDefault(ResourceStatus.BUSY, 0));

        System.out.println("Equipos Médicos - Disponibles: " +
                teamStatusCount.getOrDefault(ResourceStatus.AVAILABLE, 0) +
                ", En camino: " +
                teamStatusCount.getOrDefault(ResourceStatus.EN_ROUTE, 0) +
                ", Ocupados: " +
                teamStatusCount.getOrDefault(ResourceStatus.BUSY, 0));

        if (!activeEmergencies.isEmpty()) {
            System.out.println("\nEMERGENCIAS ACTIVAS:");
            activeEmergencies.forEach((id, emergency) -> {
                System.out.println("ID: " + id +
                        " | Gravedad: " + emergency.getSeverity() +
                        " | Estado: " + emergency.getStatus() +
                        " | Ubicación: " + emergency.getLocation() +
                        " | Tiempo: " + emergency.getElapsedTimeInMinutes() + " min");
            });
        }
        System.out.println("=====================================================================\n");
    }

    private void startEmergencySimulator() {
        if (autoSimulationEnabled) return;

        autoSimulationEnabled = true;
        simulatorThread = new Thread(() -> {
            Random random = new Random();
            String[] locations = {"Centro", "Norte", "Sur", "Este", "Oeste", "Noreste", "Sureste", "Noroeste", "Suroeste"};
            String[] descriptions = {
                    "Accidente de tráfico",
                    "Infarto",
                    "Caída",
                    "Incendio",
                    "Parto prematuro",
                    "Intoxicación",
                    "Herida por arma blanca",
                    "Crisis respiratoria",
                    "Desmayo",
                    "Quemadura"
            };

            try {
                while (autoSimulationEnabled && !Thread.currentThread().isInterrupted()) {
                    // Crear una nueva emergencia con datos aleatorios
                    EmergencySeverity severity = EmergencySeverity.values()[random.nextInt(EmergencySeverity.values().length)];
                    String location = locations[random.nextInt(locations.length)];
                    String description = descriptions[random.nextInt(descriptions.length)];

                    Emergency emergency = new Emergency(
                            emergencyIdCounter.getAndIncrement(),
                            severity,
                            location,
                            description
                    );

                    // Agregar a la cola de llamadas entrantes
                    incomingCalls.put(emergency);
                    totalEmergencies.incrementAndGet();

                    log("Nueva emergencia AUTOMÁTICA recibida: " + emergency);

                    // Esperar entre 3 y 15 segundos para la próxima emergencia
                    Thread.sleep(3000 + random.nextInt(12000));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        simulatorThread.setDaemon(true);
        simulatorThread.start();
    }

    private void stopEmergencySimulator() {
        autoSimulationEnabled = false;
        if (simulatorThread != null) {
            simulatorThread.interrupt();
        }
    }

    public class EmergencyOperator implements Runnable{

        private final int operatorId;

        public EmergencyOperator(int operatorId) {
            this.operatorId = operatorId;
        }

        @Override
        public void run() {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    // Tomar una llamada de la cola de entrantes
                    Emergency emergency = incomingCalls.take();

                    log("Operador " + operatorId + " procesando emergencia ID: " + emergency.getId());

                    // Simular tiempo para recopilar información
                    Thread.sleep(1000 + new Random().nextInt(2000));

                    // Actualizar estado y enviar a la cola de priorización
                    emergency.setStatus(EmergencyStatus.TRIAGED);
                    prioritizedCalls.put(emergency);

                    log("Operador " + operatorId + " completó el triage de emergencia ID: " + emergency.getId() +
                            " | Severidad: " + emergency.getSeverity());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public class EmergencyDispatcher implements Runnable {

        private final int dispatcherId;

        public EmergencyDispatcher(int dispatcherId) {
            this.dispatcherId = dispatcherId;
        }

        @Override
        public void run() {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    // Tomar la emergencia con mayor prioridad
                    Emergency emergency = prioritizedCalls.take();

                    log("Despachador " + dispatcherId + " gestionando emergencia ID: " + emergency.getId());

                    // Buscar recursos disponibles
                    Resource ambulance = findAvailableResource(ResourceType.AMBULANCE);
                    Resource medicalTeam = findAvailableResource(ResourceType.MEDICAL_TEAM);

                    // Si no hay recursos disponibles, poner la emergencia de nuevo en la cola
                    if (ambulance == null || medicalTeam == null) {
                        log("Recursos insuficientes. Poniendo emergencia ID: " + emergency.getId() + " de nuevo en cola");
                        emergency.incrementWaitTime(); // Incrementar tiempo de espera para aumentar prioridad
                        prioritizedCalls.put(emergency);
                        Thread.sleep(1000); // Pequeña pausa antes de intentar siguiente emergencia
                        continue;
                    }

                    // Asignar recursos y actualizar estado
                    synchronized (emergency) {
                        ambulance.setStatus(ResourceStatus.EN_ROUTE);
                        medicalTeam.setStatus(ResourceStatus.EN_ROUTE);

                        emergency.setStatus(EmergencyStatus.RESOURCES_ASSIGNED);
                        emergency.assignResources(ambulance.getId(), medicalTeam.getId());

                        // Agregar a emergencias activas
                        activeEmergencies.put(emergency.getId(), emergency);
                    }

                    log("Despachador " + dispatcherId + " asignó recursos a emergencia ID: " + emergency.getId() +
                            " | Ambulancia: " + ambulance.getName() +
                            " | Equipo Médico: " + medicalTeam.getName());

                    // Iniciar hilo para simular la atención de la emergencia
                    startEmergencyAttention(emergency, ambulance, medicalTeam);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

            private Resource findAvailableResource (ResourceType type){
                for (Resource resource : resources.values()) {
                    if (resource.getType() == type && resource.getStatus() == ResourceStatus.AVAILABLE) {
                        if (resource.trySetStatus(ResourceStatus.AVAILABLE, ResourceStatus.RESERVED)) {
                            return resource;
                        }
                    }
                }
                return null; // No hay recursos disponibles
            }

            private void startEmergencyAttention (Emergency emergency, Resource ambulance, Resource medicalTeam){
                Thread attentionThread = new Thread(() -> {
                    try {

                        int travelTime = 2000 + new Random().nextInt(5000);
                        Thread.sleep(travelTime);

                        synchronized (emergency) {
                            ambulance.setStatus(ResourceStatus.BUSY);
                            medicalTeam.setStatus(ResourceStatus.BUSY);
                            emergency.setStatus(EmergencyStatus.IN_PROGRESS);
                        }

                        log("Recursos llegaron al lugar de emergencia ID: " + emergency.getId() +
                                " | Ubicación: " + emergency.getLocation());

                        int attentionTime;
                        switch (emergency.getSeverity()) {
                            case CRITICAL: attentionTime = 4000 + new Random().nextInt(3000); break;
                            case SERIOUS: attentionTime = 3000 + new Random().nextInt(3000); break;
                            case MODERATE: attentionTime = 2000 + new Random().nextInt(3000); break;
                            default: attentionTime = 1000 + new Random().nextInt(2000);
                        }
                        Thread.sleep(attentionTime);

                        if (emergency.getSeverity() == EmergencySeverity.CRITICAL ||
                                emergency.getSeverity() == EmergencySeverity.SERIOUS) {

                            emergency.setStatus(EmergencyStatus.TRANSPORTING);
                            log("Trasladando paciente de emergencia ID: " + emergency.getId() + " al hospital");


                            Thread.sleep(2000 + new Random().nextInt(3000));
                        }

                        synchronized (emergency) {
                            emergency.setStatus(EmergencyStatus.COMPLETED);
                            activeEmergencies.remove(emergency.getId());
                            completedEmergencies.incrementAndGet();


                            ambulance.setStatus(ResourceStatus.AVAILABLE);
                            medicalTeam.setStatus(ResourceStatus.AVAILABLE);
                        }

                        log("Emergencia ID: " + emergency.getId() + " completada. Recursos liberados.");

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });

                attentionThread.setDaemon(true);
                attentionThread.start();
            }
        }

    private void log(String message) {
        System.out.println("[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + message);
    }

    private void shutdown() {
        System.out.println("Cerrando sistema de emergencias...");
        autoSimulationEnabled = false;

        operatorPool.shutdown();
        dispatcherPool.shutdown();
        monitoringService.shutdown();

        if (simulatorThread != null) {
            simulatorThread.interrupt();
        }

        System.out.println("Sistema cerrado exitosamente.");
        System.exit(0);
    }
}
