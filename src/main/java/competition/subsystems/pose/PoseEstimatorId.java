package competition.subsystems.pose;

/**
 * Identifies each pose estimator in {@link PoseSubsystem}.
 */
public enum PoseEstimatorId {
    /** Gyro + wheel odometry only. Used when vision is disabled or suppressed. */
    WHEELS_ONLY,
    /** Gyro + wheel odometry fused with AprilTag vision measurements. */
    VISION_FUSED
}
