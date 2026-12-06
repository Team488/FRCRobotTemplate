package competition.subsystems.pose;

import java.util.Optional;
import java.util.function.Supplier;

import javax.inject.Inject;
import javax.inject.Singleton;

import org.wpilib.command2.Command;
import org.wpilib.command2.Commands;
import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Pose3d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.geometry.Rotation3d;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.kinematics.SwerveModulePosition;
import org.wpilib.math.util.MathUtil;
import org.wpilib.tunable.TunableBoolean;
import org.wpilib.tunable.TunableDouble;

import xbot.common.controls.sensors.XGyro.XGyroFactory;
import xbot.common.properties.TunableFactory;
import xbot.common.properties.TunableLevel;
import xbot.common.subsystems.pose.BasePoseSubsystem;
import xbot.common.subsystems.pose.estimation.AprilTagVisionPoseUpdater;
import xbot.common.subsystems.pose.estimation.OdometryUpdater;
import xbot.common.subsystems.pose.estimation.XPoseEstimatorConfig;
import xbot.common.subsystems.pose.estimation.XbotPoseEstimators;
import xbot.common.subsystems.vision.AprilTagVisionSubsystem;

import competition.subsystems.drive.DriveSubsystem;

@Singleton
public class PoseSubsystem extends BasePoseSubsystem {

    private final XbotPoseEstimators<PoseEstimatorId> poseEstimators;
    protected Optional<SwerveModulePosition[]> simulatedModulePositions = Optional.empty();

    private final DriveSubsystem drive;
    private final AprilTagVisionSubsystem aprilTagVisionSubsystem;
    private final TunableBoolean useVisionAssistedPose;
    private final TunableBoolean reportCameraPoses;
    private final TunableDouble isFacingTargetMarginOfError;

    private boolean preferOdometryToVision = false;

    @Inject
    public PoseSubsystem(XGyroFactory gyroFactory, TunableFactory tf, DriveSubsystem drive, AprilTagVisionSubsystem aprilTagVisionSubsystem) {
        super(gyroFactory, tf);
        this.drive = drive;
        this.aprilTagVisionSubsystem = aprilTagVisionSubsystem;

        useVisionAssistedPose = tf.createBoolean("UseVisionAssistedPose", true, TunableLevel.Important);
        reportCameraPoses = tf.createBoolean("ReportCameraPoses", false, TunableLevel.Important);
        isFacingTargetMarginOfError = tf.createDouble("IsFacingTargetMarginOfErrorDegrees", 2, TunableLevel.Important);

        var kinematics = drive.getSwerveDriveKinematics();
        var odometry = new OdometryUpdater<>(this::getCurrentHeadingGyroOnly, this::getSwerveModulePositions);
        poseEstimators = new XbotPoseEstimators<>(PoseEstimatorId.class, PoseEstimatorId.VISION_FUSED, getPrefix(),
                XPoseEstimatorConfig.swerve(PoseEstimatorId.WHEELS_ONLY, kinematics, odometry).build(),
                XPoseEstimatorConfig.swerve(PoseEstimatorId.VISION_FUSED, kinematics, odometry)
                        .withUpdaters(new AprilTagVisionPoseUpdater<>(aprilTagVisionSubsystem)).build());
    }

    public XbotPoseEstimators<PoseEstimatorId> getPoseEstimators() {
        return poseEstimators;
    }

    /**
     * @return the estimator that drives the robot pose: vision-fused unless vision is disabled or suppressed
     */
    private PoseEstimatorId getActiveEstimatorId() {
        return useVisionAssistedPose.get() && !preferOdometryToVision ? PoseEstimatorId.VISION_FUSED : PoseEstimatorId.WHEELS_ONLY;
    }

    @Override
    protected double getLeftDriveDistance() {
        return drive.getLeftTotalDistance();
    }

    @Override
    protected double getRightDriveDistance() {
        return drive.getRightTotalDistance();
    }

    @Override
    protected void updateOdometry() {
        poseEstimators.setPrimary(getActiveEstimatorId());
        poseEstimators.updateAll();

        Pose2d robotPose = getCurrentPose2d();
        aKitLog.record("RobotPose", robotPose);

        if (reportCameraPoses.get()) {
            var robotPose3d = new Pose3d(robotPose.getX(), robotPose.getY(), -0.5, // Reverse offset in AdvantageScope
                    new Rotation3d(robotPose.getRotation()));
            for (int i = 0; i < aprilTagVisionSubsystem.getCameraCount(); i++) {
                aKitLog.record("CameraPose/" + i, robotPose3d.transformBy(aprilTagVisionSubsystem.getCameraPosition(i)));
            }
        }

        totalDistanceX = robotPose.getX();
        totalDistanceY = robotPose.getY();

        double prevTotalDistanceX = totalDistanceX;
        double prevTotalDistanceY = totalDistanceY;
        this.velocityX = ((totalDistanceX - prevTotalDistanceX));
        this.velocityY = ((totalDistanceY - prevTotalDistanceY));
        this.totalVelocity = (Math.sqrt(Math.pow(velocityX, 2.0) + Math.pow(velocityY, 2.0))); // Unnecessary?
    }

    @Override
    public Pose2d getCurrentPose2d() {
        return poseEstimators.getPose(getActiveEstimatorId());
    }

    @Override
    public Rotation2d getCurrentHeading() {
        return getCurrentPose2d().getRotation();
    }

    private SwerveModulePosition[] getSwerveModulePositions() {
        // if we have simulated data, return that directly instead of asking the
        // modules
        if (simulatedModulePositions.isPresent()) {
            return simulatedModulePositions.get();
        }
        return new SwerveModulePosition[] { drive.getFrontLeftSwerveModuleSubsystem().getCurrentPosition(),
                drive.getFrontRightSwerveModuleSubsystem().getCurrentPosition(), drive.getRearLeftSwerveModuleSubsystem().getCurrentPosition(),
                drive.getRearRightSwerveModuleSubsystem().getCurrentPosition() };
    }

    public void setCurrentPosition(double newXPositionMeters, double newYPositionMeters, Rotation2d heading) {
        super.setCurrentPosition(newXPositionMeters, newYPositionMeters);
        super.setCurrentHeading(heading.getDegrees());
        poseEstimators.resetAll(new Pose2d(newXPositionMeters, newYPositionMeters, heading));
    }

    public void setCurrentPoseInMeters(Pose2d newPoseInMeters) {
        setCurrentPosition(newPoseInMeters.getTranslation().getX(), newPoseInMeters.getTranslation().getY(), newPoseInMeters.getRotation());
    }

    // used by the physics simulator to mock what the swerve modules are doing
    // currently for pose estimation
    public void ingestSimulatedSwerveModulePositions(SwerveModulePosition[] positions) {
        this.simulatedModulePositions = Optional.of(positions);
    }

    /**
     * While true, the robot pose comes from wheel odometry instead of the vision-fused estimate. Turning it on snaps all
     * estimators to the vision-fused pose first so callers don't see a jump.
     *
     * @param preferOdometryToVision
     *            whether to suppress vision in the robot pose
     */
    public void setPreferOdometryToVision(boolean preferOdometryToVision) {
        this.preferOdometryToVision = preferOdometryToVision;
        if (preferOdometryToVision) {
            poseEstimators.snapAllTo(PoseEstimatorId.VISION_FUSED);
        }
    }

    /**
     * @return a command that resets the wheels-only estimate to the current vision-fused estimate
     */
    public Command getSnapOdometryPoseToVisionPoseCommand() {
        return Commands.runOnce(() -> poseEstimators.snapAllTo(PoseEstimatorId.VISION_FUSED)).ignoringDisable(true);
    }

    /**
     * @param pose
     *            the pose to reset the estimators to
     * @return a command that resets every estimator to the given pose
     */
    public Command getResetPoseCommand(Pose2d pose) {
        return Commands.runOnce(() -> poseEstimators.resetAll(pose)).ignoringDisable(true);
    }

    /**
     * @param pose
     *            the new robot pose (also resets the gyro heading)
     * @return a command that sets the robot pose
     */
    public Command createSetPositionCommand(Pose2d pose) {
        return Commands.runOnce(() -> setCurrentPoseInMeters(pose)).ignoringDisable(true);
    }

    /**
     * @param poseSupplier
     *            supplies the new robot pose when the command runs (also resets the gyro heading)
     * @return a command that sets the robot pose
     */
    public Command createSetPositionCommand(Supplier<Pose2d> poseSupplier) {
        return Commands.runOnce(() -> setCurrentPoseInMeters(poseSupplier.get())).ignoringDisable(true);
    }

    public boolean isFacingTarget(Translation2d target) {
        return isFacingTarget(target, Rotation2d.ZERO);
    }

    public boolean isFacingTarget(Translation2d target, Rotation2d desiredHeadingOffset) {
        Rotation2d desiredHeading = desiredHeadingToTarget(target, desiredHeadingOffset);
        double angleError = Math.abs(MathUtil.angleModulus(desiredHeading.getRadians() - getCurrentHeading().getRadians()));
        return Math.toDegrees(angleError) < isFacingTargetMarginOfError.get();
    }

    public Rotation2d desiredHeadingToTarget(Translation2d target) {
        return desiredHeadingToTarget(target, Rotation2d.ZERO);
    }

    public Rotation2d desiredHeadingToTarget(Translation2d target, Rotation2d desiredHeadingOffset) {
        Pose2d currentPose = getCurrentPose2d();
        Translation2d vectorToTarget = target.minus(currentPose.getTranslation());
        if (vectorToTarget.getNorm() < 0.01) {
            return currentPose.getRotation();
        }
        return vectorToTarget.getAngle().map(angle -> angle.plus(desiredHeadingOffset)).orElse(currentPose.getRotation());
    }
}
