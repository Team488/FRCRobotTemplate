package competition.subsystems.pose;

import java.util.Optional;

import javax.inject.Inject;
import javax.inject.Singleton;

import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.kinematics.SwerveModulePosition;

import xbot.common.controls.sensors.XGyro.XGyroFactory;
import xbot.common.properties.TunableFactory;
import xbot.common.subsystems.pose.BasePoseSubsystem;
import xbot.common.subsystems.pose.estimation.OdometryUpdater;
import xbot.common.subsystems.pose.estimation.XPoseEstimatorConfig;
import xbot.common.subsystems.pose.estimation.XbotPoseEstimators;

import competition.subsystems.drive.DriveSubsystem;

@Singleton
public class PoseSubsystem extends BasePoseSubsystem {

    private final XbotPoseEstimators<PoseEstimatorId> poseEstimators;
    protected Optional<SwerveModulePosition[]> simulatedModulePositions = Optional.empty();

    private final DriveSubsystem drive;

    @Inject
    public PoseSubsystem(XGyroFactory gyroFactory, TunableFactory tf, DriveSubsystem drive) {
        super(gyroFactory, tf);
        this.drive = drive;

        var odometry = new OdometryUpdater<>(this::getCurrentHeadingGyroOnly, this::getSwerveModulePositions);
        // To add vision: add VISION_FUSED to PoseEstimatorId and another config with
        // .withUpdaters(new AprilTagVisionPoseUpdater<>(aprilTagVisionSubsystem)), then make it the primary.
        poseEstimators = new XbotPoseEstimators<>(PoseEstimatorId.class, PoseEstimatorId.WHEELS_ONLY, getPrefix(),
                XPoseEstimatorConfig.swerve(PoseEstimatorId.WHEELS_ONLY, drive.getSwerveDriveKinematics(), odometry).build());
    }

    public XbotPoseEstimators<PoseEstimatorId> getPoseEstimators() {
        return poseEstimators;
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
        poseEstimators.updateAll();

        Pose2d estimatedPosition = new Pose2d(poseEstimators.getPrimaryPose().getTranslation(), getCurrentHeading());
        aKitLog.record("RobotPose", estimatedPosition);

        totalDistanceX = estimatedPosition.getX();
        totalDistanceY = estimatedPosition.getY();

        double prevTotalDistanceX = totalDistanceX;
        double prevTotalDistanceY = totalDistanceY;
        this.velocityX = ((totalDistanceX - prevTotalDistanceX));
        this.velocityY = ((totalDistanceY - prevTotalDistanceY));
        this.totalVelocity = (Math.sqrt(Math.pow(velocityX, 2.0) + Math.pow(velocityY, 2.0))); // Unnecessary?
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
        poseEstimators.resetAll(new Pose2d(newXPositionMeters, newYPositionMeters, this.getCurrentHeading()));
    }

    public void setCurrentPoseInMeters(Pose2d newPoseInMeters) {
        setCurrentPosition(newPoseInMeters.getTranslation().getX(), newPoseInMeters.getTranslation().getY(), newPoseInMeters.getRotation());
    }

    // used by the physics simulator to mock what the swerve modules are doing
    // currently for pose estimation
    public void ingestSimulatedSwerveModulePositions(SwerveModulePosition[] positions) {
        this.simulatedModulePositions = Optional.of(positions);
    }
}
