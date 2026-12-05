package competition.subsystems.drive;

import javax.inject.Inject;
import javax.inject.Singleton;

import com.ctre.phoenix6.Utils;
import com.ctre.phoenix6.swerve.SwerveDrivetrain.SwerveDriveState;
import com.ctre.phoenix6.swerve.SwerveRequest;

import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.kinematics.ChassisVelocities;
import org.wpilib.system.Notifier;
import org.wpilib.system.RobotController;

import xbot.common.command.BaseRobot;
import xbot.common.command.BaseSubsystem;

import competition.electrical_contract.ctre.Tuner2025.TunerSwerveDrivetrain;
import competition.electrical_contract.ctre.XTunerSwerveContract;

import static org.wpilib.units.Units.Meters;
import static org.wpilib.units.Units.MetersPerSecond;

/**
 * Swerve drive built on CTRE's Phoenix 6 {@code SwerveDrivetrain}, configured from an injected
 * {@link XTunerSwerveContract} (Tuner X constants) rather than the xbot swerve electrical contract.
 *
 * <p>
 * Constructing this creates the TalonFX/CANcoder/Pigeon2 devices, so only inject it on robots that use the CTRE drive;
 * the xbot {@link DriveSubsystem} would otherwise fight over the same CAN IDs.
 */
@Singleton
public class CTREDriveSubsystem extends BaseSubsystem {
    private final XTunerSwerveContract tunerContract;
    private final TunerSwerveDrivetrain drivetrain;

    private final SwerveRequest.ApplyRobotVelocity applyRobotVelocity = new SwerveRequest.ApplyRobotVelocity();
    private final SwerveRequest.SwerveDriveBrake brake = new SwerveRequest.SwerveDriveBrake();
    private final SwerveRequest.Idle idle = new SwerveRequest.Idle();
    private final SwerveRequest.SysIdSwerveTranslation characterization = new SwerveRequest.SysIdSwerveTranslation();

    /** Faster than the 20ms robot loop so the simulated PID loops behave more like the real devices. */
    private static final double SIM_LOOP_PERIOD_SECONDS = 0.004;
    private Notifier simNotifier;
    private double lastSimTime;

    @Inject
    public CTREDriveSubsystem(XTunerSwerveContract tunerContract) {
        log.info("Creating CTREDriveSubsystem");
        this.tunerContract = tunerContract;
        this.drivetrain = new TunerSwerveDrivetrain(tunerContract.getDrivetrainConstants(), tunerContract.getModules());

        if (BaseRobot.isSimulation()) {
            startSimThread();
        }
    }

    /**
     * Steps the simulated TalonFX/CANcoder/Pigeon2 devices. Without this the sim devices never move, so the robot can't be
     * driven in simulation.
     */
    private void startSimThread() {
        lastSimTime = Utils.getCurrentTimeSeconds();
        simNotifier = new Notifier(() -> {
            double currentTime = Utils.getCurrentTimeSeconds();
            double deltaTime = currentTime - lastSimTime;
            lastSimTime = currentTime;
            drivetrain.updateSimState(deltaTime, RobotController.getBatteryVoltage());
        });
        simNotifier.startPeriodic(SIM_LOOP_PERIOD_SECONDS);
    }

    /** The underlying CTRE drivetrain, for anything not wrapped here (telemetry, SysId, sim state). */
    public TunerSwerveDrivetrain getDrivetrain() {
        return drivetrain;
    }

    public SwerveDriveState getState() {
        return drivetrain.getState();
    }

    /** Runs the drive at the desired robot-relative velocity. */
    public void runVelocity(ChassisVelocities robotRelativeVelocity) {
        drivetrain.setControl(applyRobotVelocity.withVelocity(robotRelativeVelocity));
    }

    /** Stops the drive and lets the wheels coast/brake per their neutral mode. */
    public void stop() {
        drivetrain.setControl(idle);
    }

    /** Stops the drive and turns the modules to an X arrangement to resist movement. */
    public void stopWithX() {
        drivetrain.setControl(brake);
    }

    /** Applies a translation voltage to all drive motors, for feedforward characterization. */
    public void runCharacterization(double volts) {
        drivetrain.setControl(characterization.withVolts(volts));
    }

    /** Average drive-wheel speed in meters/sec, for feedforward characterization. */
    public double getFFCharacterizationVelocity() {
        double sum = 0.0;
        var velocities = getState().ModuleVelocities;
        for (var velocity : velocities) {
            sum += Math.abs(velocity.velocity);
        }
        return sum / velocities.length;
    }

    /** Each module's drive position in wheel radians, for wheel radius characterization. */
    public double[] getWheelRadiusCharacterizationPositions() {
        var positions = getState().ModulePositions;
        var modules = tunerContract.getModules();
        double[] radians = new double[positions.length];
        for (int i = 0; i < positions.length; i++) {
            radians[i] = positions[i].distance / modules[i].WheelRadius;
        }
        return radians;
    }

    public Pose2d getPose() {
        return getState().Pose;
    }

    public Rotation2d getRotation() {
        return getPose().getRotation();
    }

    public void resetPose(Pose2d pose) {
        drivetrain.resetPose(pose);
    }

    public void addVisionMeasurement(Pose2d visionPose, double timestampSeconds) {
        drivetrain.addVisionMeasurement(visionPose, timestampSeconds);
    }

    public double getMaxLinearSpeedMetersPerSec() {
        return tunerContract.getSpeedAt12Volts().in(MetersPerSecond);
    }

    public double getMaxAngularSpeedRadPerSec() {
        return getMaxLinearSpeedMetersPerSec() / getDriveBaseRadius();
    }

    /** Distance from the robot center to the furthest module, in meters. */
    public double getDriveBaseRadius() {
        return tunerContract.getDriveBaseRadius().in(Meters);
    }

    @Override
    public void periodic() {
        super.periodic();
        var state = getState();
        aKitLog.record("Pose", state.Pose);
        aKitLog.record("Velocity", state.Velocity);
        aKitLog.record("ModuleStates", state.ModuleVelocities);
        aKitLog.record("ModuleTargets", state.ModuleTargets);
    }
}
