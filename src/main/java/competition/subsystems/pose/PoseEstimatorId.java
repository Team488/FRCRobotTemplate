package competition.subsystems.pose;

/**
 * Identifies each pose estimator in {@link PoseSubsystem}. Add an entry (e.g. VISION_FUSED) and a matching
 * XPoseEstimatorConfig when the robot gains another pose source.
 */
public enum PoseEstimatorId {
    /** Gyro + wheel odometry only. */
    WHEELS_ONLY
}
