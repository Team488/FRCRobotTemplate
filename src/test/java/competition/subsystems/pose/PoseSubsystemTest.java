package competition.subsystems.pose;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.kinematics.SwerveModulePosition;

import competition.BaseCompetitionTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PoseSubsystemTest extends BaseCompetitionTest {

    private static final double EPSILON = 1e-6;

    private PoseSubsystem pose;

    @BeforeEach
    public void setupPose() {
        pose = (PoseSubsystem) getInjectorComponent().poseSubsystem();
        timer.advanceTimeInSecondsBy(10);
        pose.periodic();
    }

    @Test
    public void setCurrentPoseResetsEstimatorsAndHeading() {
        pose.setCurrentPoseInMeters(new Pose2d(2, 3, Rotation2d.fromDegrees(90)));
        pose.periodic();

        assertEquals(2.0, pose.getCurrentPose2d().getX(), EPSILON);
        assertEquals(3.0, pose.getCurrentPose2d().getY(), EPSILON);
        assertEquals(90.0, pose.getCurrentHeading().getDegrees(), EPSILON);
        assertEquals(pose.getCurrentPose2d().getTranslation(), pose.getPoseEstimators().getPrimaryPose().getTranslation());
    }

    @Test
    public void wheelOdometryMovesPoseInFieldFrame() {
        pose.ingestSimulatedSwerveModulePositions(modulesAt(0));
        pose.setCurrentPoseInMeters(new Pose2d(2, 3, Rotation2d.fromDegrees(90)));

        // Drive 1m forward in the robot frame; at 90 degrees that is +Y on the field.
        pose.ingestSimulatedSwerveModulePositions(modulesAt(1));
        pose.periodic();

        assertEquals(2.0, pose.getCurrentPose2d().getX(), EPSILON);
        assertEquals(4.0, pose.getCurrentPose2d().getY(), EPSILON);
    }

    @Test
    public void robotPoseFollowsVisionFusedUntilOdometryIsPreferred() {
        pose.setCurrentPoseInMeters(new Pose2d(1, 1, Rotation2d.ZERO));
        var visionFused = pose.getPoseEstimators().get(PoseEstimatorId.VISION_FUSED).orElseThrow();
        visionFused.resetTranslation(new Translation2d(3, 1));

        assertEquals(3.0, pose.getCurrentPose2d().getX(), EPSILON);

        // Preferring odometry snaps wheels-only to the vision estimate, so the pose doesn't jump.
        pose.setPreferOdometryToVision(true);
        assertEquals(3.0, pose.getCurrentPose2d().getX(), EPSILON);

        visionFused.resetTranslation(new Translation2d(5, 1));
        assertEquals(3.0, pose.getCurrentPose2d().getX(), EPSILON);

        pose.setPreferOdometryToVision(false);
        assertEquals(5.0, pose.getCurrentPose2d().getX(), EPSILON);
    }

    @Test
    public void isFacingTargetUsesCurrentHeading() {
        pose.setCurrentPoseInMeters(new Pose2d(0, 0, Rotation2d.fromDegrees(90)));
        pose.periodic();

        assertTrue(pose.isFacingTarget(new Translation2d(0, 5)));
        assertFalse(pose.isFacingTarget(new Translation2d(5, 0)));
        assertTrue(pose.isFacingTarget(new Translation2d(5, 0), Rotation2d.fromDegrees(90)));
        assertEquals(0.0, pose.desiredHeadingToTarget(new Translation2d(5, 0)).getDegrees(), EPSILON);
    }

    private static SwerveModulePosition[] modulesAt(double meters) {
        return new SwerveModulePosition[] { new SwerveModulePosition(meters, Rotation2d.ZERO), new SwerveModulePosition(meters, Rotation2d.ZERO),
                new SwerveModulePosition(meters, Rotation2d.ZERO), new SwerveModulePosition(meters, Rotation2d.ZERO) };
    }
}
