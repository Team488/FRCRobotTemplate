package competition.electrical_contract.ctre;

import org.junit.jupiter.api.Test;

import competition.BaseCompetitionTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class Tuner2025Test extends BaseCompetitionTest {
    @Test
    public void testTunerConstants() {
        XTunerSwerveContract tuner = new Tuner2025();

        assertEquals(10, tuner.getDrivetrainConstants().Pigeon2Id);

        var modules = tuner.getModules();
        int[][] expectedDriveSteerEncoder = { { 29, 28, 51 }, { 39, 38, 54 }, { 20, 21, 52 }, { 31, 30, 53 } };
        for (int i = 0; i < modules.length; i++) {
            assertEquals(expectedDriveSteerEncoder[i][0], modules[i].DriveMotorId);
            assertEquals(expectedDriveSteerEncoder[i][1], modules[i].SteerMotorId);
            assertEquals(expectedDriveSteerEncoder[i][2], modules[i].EncoderId);
        }

        // 11.5" x 11.5" module offsets -> radius = 11.5 * sqrt(2) inches
        assertEquals(Math.hypot(0.2921, 0.2921), tuner.getDriveBaseRadius().baseUnitMagnitude(), 1e-6);
    }
}
