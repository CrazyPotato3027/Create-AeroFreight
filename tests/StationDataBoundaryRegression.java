// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/StationDataBoundaryRegression.java .
/** 验证站点存档访问和世界生成登记通过抽象边界连接。 */
public final class StationDataBoundaryRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = read(root, "GeneratedMod.java");
        String repository = read(root, "application/station/StationDataRepository.java");
        String registration = read(root, "application/station/StationRegistrationService.java");
        String defaultRegistration = read(root, "application/station/DefaultStationRegistrationService.java");
        String savedDataRepository = read(root, "infrastructure/neoforge/SavedDataStationRepository.java");
        String services = read(root, "bootstrap/StationServices.java");
        String defaultPiece = read(root, "FreightStationDefaultPiece.java");
        String compatPiece = read(root, "FreightStationPiece.java");

        require(repository.contains("interface StationDataRepository")
                        && repository.contains("wildStations(ServerLevel level)")
                        && repository.contains("playerStations(ServerLevel level)"),
                "station data access must have a wild/player repository contract");
        require(savedDataRepository.contains("implements StationDataRepository")
                        && savedDataRepository.contains("StationWorldData.get(level)")
                        && savedDataRepository.contains("PlayerStationData.get(level)"),
                "SavedData access must be isolated in the infrastructure repository");

        require(registration.contains("interface StationRegistrationService")
                        && registration.contains("void queueDefault(")
                        && registration.contains("void queueCompatible(")
                        && registration.contains("void queueRejected(")
                        && registration.contains("void drain("),
                "station registration must expose a complete service contract");
        require(defaultRegistration.contains("implements StationRegistrationService")
                        && defaultRegistration.contains("DefaultStationRegistrationService(StationDataRepository stationData)"),
                "the default registration service must depend on the repository abstraction");
        require(!defaultRegistration.contains("StationWorldData.get(")
                        && !defaultRegistration.contains("PlayerStationData.get("),
                "the application service must not fetch SavedData directly");
        require(defaultRegistration.contains("pendingByLevel.compute(level")
                        && defaultRegistration.contains("pendingByLevel.computeIfPresent(level"),
                "queue insertion and empty-queue removal must be atomic per world");

        require(services.contains("StationDataRepository DATA")
                        && services.contains("StationRegistrationService REGISTRATIONS")
                        && services.contains("new DefaultStationRegistrationService(DATA)"),
                "the station composition root must expose services through interfaces");
        require(defaultPiece.contains("StationServices.registrations().queueDefault")
                        && compatPiece.contains("StationServices.registrations().queueCompatible")
                        && compatPiece.contains("StationServices.registrations().queueRejected"),
                "structure pieces must send registration work through the service boundary");

        require(!generated.contains("PENDING_STATION_REGISTRATIONS")
                        && !generated.contains("REJECTED_STATION_REGISTRATIONS")
                        && !generated.contains("PendingStationRegistrations"),
                "the mod entry must no longer own station registration state");
        require(generated.contains("StationServices.registrations().drain(level)")
                        && generated.contains("StationServices.data().wildStations(level)")
                        && generated.contains("StationServices.data().playerStations(level)"),
                "world maintenance must consume the station service abstractions");

        System.out.println("站点数据边界回归通过：SavedData 获取与并行登记队列已从主类抽离。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
