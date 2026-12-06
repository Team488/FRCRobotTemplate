// Copyright (c) 2021-2026 Littleton Robotics
// http://github.com/Mechanical-Advantage
//
// Use of this source code is governed by a BSD
// license that can be found in the LICENSE file
// at the root directory of this project.

package competition.subsystems.drive.commands;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.LinkedList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import org.wpilib.command2.Command;
import org.wpilib.command2.Commands;
import org.wpilib.driverstation.Alliance;
import org.wpilib.driverstation.MatchState;
import org.wpilib.math.controller.ProfiledPIDController;
import org.wpilib.math.filter.SlewRateLimiter;
import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.geometry.Transform2d;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.kinematics.ChassisVelocities;
import org.wpilib.math.trajectory.TrapezoidProfile;
import org.wpilib.math.util.MathUtil;
import org.wpilib.math.util.Units;
import org.wpilib.system.Timer;

import competition.subsystems.drive.CTREDriveSubsystem;

/** Joystick and characterization commands for {@link CTREDriveSubsystem}, ported from AdvantageKit's DriveCommands. */
public final class CTREDriveCommands {
    private static final double DEADBAND = 0.15;
    private static final double ANGLE_KP = 5.0;
    private static final double ANGLE_KD = 0.4;
    private static final double ANGLE_MAX_VELOCITY = 8.0;
    private static final double ANGLE_MAX_ACCELERATION = 20.0;
    private static final double FF_START_DELAY = 2.0; // Secs
    private static final double FF_RAMP_RATE = 0.1; // Volts/Sec
    private static final double WHEEL_RADIUS_MAX_VELOCITY = 0.25; // Rad/Sec
    private static final double WHEEL_RADIUS_RAMP_RATE = 0.05; // Rad/Sec^2

    // With no driver input, lock the wheels in an X pattern so the robot can't be pushed
    private static final boolean STOP_WITH_X_ON_IDLE = true;

    // Desired max driver speed at full stick
    private static final double MAX_SPEED_METERS_PER_SEC = 2.0;

    private CTREDriveCommands() {
    }

    /** Returns the desired max linear speed, capped at what the robot can physically reach. */
    private static double getMaxLinearSpeedMetersPerSec(CTREDriveSubsystem drive) {
        return Math.clamp(MAX_SPEED_METERS_PER_SEC, 0.0, drive.getMaxLinearSpeedMetersPerSec());
    }

    /** Returns the max angular speed, scaled down by the same ratio as the linear speed. */
    private static double getMaxAngularSpeedRadPerSec(CTREDriveSubsystem drive) {
        return drive.getMaxAngularSpeedRadPerSec() * getMaxLinearSpeedMetersPerSec(drive) / drive.getMaxLinearSpeedMetersPerSec();
    }

    private static Translation2d getLinearVelocityFromJoysticks(double x, double y) {
        // Apply deadband
        double linearMagnitude = MathUtil.applyDeadband(Math.hypot(x, y), DEADBAND);
        Rotation2d linearDirection = new Rotation2d(Math.atan2(y, x));

        // Square magnitude for more precise control
        linearMagnitude = linearMagnitude * linearMagnitude;

        // Return new linear velocity
        return new Pose2d(Translation2d.ZERO, linearDirection).transformBy(new Transform2d(linearMagnitude, 0.0, Rotation2d.ZERO))
                .getTranslation();
    }

    private static boolean isRedAlliance() {
        return MatchState.getAlliance().map(alliance -> alliance == Alliance.RED).orElse(false);
    }

    /** Converts field-relative velocities to robot-relative, flipping for the red alliance's driver perspective. */
    private static void runFieldRelative(CTREDriveSubsystem drive, ChassisVelocities fieldRelative) {
        Rotation2d heading = isRedAlliance() ? drive.getRotation().plus(Rotation2d.PI) : drive.getRotation();
        drive.runVelocity(fieldRelative.toRobotRelative(heading));
    }

    /** Field relative drive command using two joysticks (controlling linear and angular velocities). */
    public static Command joystickDrive(CTREDriveSubsystem drive, DoubleSupplier xSupplier, DoubleSupplier ySupplier,
            DoubleSupplier omegaSupplier) {
        return Commands.run(() -> {
            // Read raw joystick inputs to determine whether the driver is commanding movement
            double xInput = xSupplier.getAsDouble();
            double yInput = ySupplier.getAsDouble();
            double rawOmega = omegaSupplier.getAsDouble();

            if (STOP_WITH_X_ON_IDLE && Math.hypot(xInput, yInput) < DEADBAND && Math.abs(rawOmega) < DEADBAND) {
                drive.stopWithX();
                return;
            }

            // Get linear velocity
            Translation2d linearVelocity = getLinearVelocityFromJoysticks(xInput, yInput);

            // Apply rotation deadband, then square for more precise control
            double omega = MathUtil.applyDeadband(rawOmega, DEADBAND);
            omega = Math.copySign(omega * omega, omega);

            // Convert to field relative velocities & send command
            runFieldRelative(drive, new ChassisVelocities(linearVelocity.getX() * getMaxLinearSpeedMetersPerSec(drive),
                    linearVelocity.getY() * getMaxLinearSpeedMetersPerSec(drive), omega * getMaxAngularSpeedRadPerSec(drive)));
        }, drive);
    }

    /**
     * Field relative drive command using joystick for linear control and PID for angular control. Possible use cases
     * include snapping to an angle, aiming at a vision target, or controlling absolute rotation with a joystick.
     */
    public static Command joystickDriveAtAngle(CTREDriveSubsystem drive, DoubleSupplier xSupplier, DoubleSupplier ySupplier,
            Supplier<Rotation2d> rotationSupplier) {

        // Create PID controller
        ProfiledPIDController angleController = new ProfiledPIDController(ANGLE_KP, 0.0, ANGLE_KD,
                new TrapezoidProfile.Constraints(ANGLE_MAX_VELOCITY, ANGLE_MAX_ACCELERATION));
        angleController.enableContinuousInput(-Math.PI, Math.PI);

        // Construct command
        return Commands.run(() -> {
            // Get linear velocity
            Translation2d linearVelocity = getLinearVelocityFromJoysticks(xSupplier.getAsDouble(), ySupplier.getAsDouble());

            // Calculate angular speed
            double omega = angleController.calculate(drive.getRotation().getRadians(), rotationSupplier.get().getRadians());

            // Convert to field relative velocities & send command
            runFieldRelative(drive, new ChassisVelocities(linearVelocity.getX() * getMaxLinearSpeedMetersPerSec(drive),
                    linearVelocity.getY() * getMaxLinearSpeedMetersPerSec(drive), omega));
        }, drive)
                // Reset PID controller when command starts
                .beforeStarting(() -> angleController.reset(drive.getRotation().getRadians()));
    }

    /**
     * Measures the velocity feedforward constants for the drive motors.
     *
     * <p>
     * This command should only be used in voltage control mode.
     */
    public static Command feedforwardCharacterization(CTREDriveSubsystem drive) {
        List<Double> velocitySamples = new LinkedList<>();
        List<Double> voltageSamples = new LinkedList<>();
        Timer timer = new Timer();

        return Commands.sequence(
                // Reset data
                Commands.runOnce(() -> {
                    velocitySamples.clear();
                    voltageSamples.clear();
                }),

                // Allow modules to orient
                Commands.run(() -> drive.runCharacterization(0.0), drive).withTimeout(FF_START_DELAY),

                // Start timer
                Commands.runOnce(timer::restart),

                // Accelerate and gather data
                Commands.run(() -> {
                    double voltage = timer.get() * FF_RAMP_RATE;
                    drive.runCharacterization(voltage);
                    velocitySamples.add(drive.getFFCharacterizationVelocity());
                    voltageSamples.add(voltage);
                }, drive)

                        // When cancelled, calculate and print results
                        .finallyDo(() -> {
                            int n = velocitySamples.size();
                            double sumX = 0.0;
                            double sumY = 0.0;
                            double sumXY = 0.0;
                            double sumX2 = 0.0;
                            for (int i = 0; i < n; i++) {
                                sumX += velocitySamples.get(i);
                                sumY += voltageSamples.get(i);
                                sumXY += velocitySamples.get(i) * voltageSamples.get(i);
                                sumX2 += velocitySamples.get(i) * velocitySamples.get(i);
                            }
                            double kS = (sumY * sumX2 - sumX * sumXY) / (n * sumX2 - sumX * sumX);
                            double kV = (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX);

                            NumberFormat formatter = new DecimalFormat("#0.00000");
                            System.out.println("********** Drive FF Characterization Results **********");
                            System.out.println("\tkS: " + formatter.format(kS));
                            System.out.println("\tkV: " + formatter.format(kV));
                        }));
    }

    /** Measures the robot's wheel radius by spinning in a circle. */
    public static Command wheelRadiusCharacterization(CTREDriveSubsystem drive) {
        SlewRateLimiter limiter = new SlewRateLimiter(WHEEL_RADIUS_RAMP_RATE);
        WheelRadiusCharacterizationState state = new WheelRadiusCharacterizationState();

        return Commands.parallel(
                // Drive control sequence
                Commands.sequence(
                        // Reset acceleration limiter
                        Commands.runOnce(() -> limiter.reset(0.0)),

                        // Turn in place, accelerating up to full speed
                        Commands.run(() -> {
                            double speed = limiter.calculate(WHEEL_RADIUS_MAX_VELOCITY);
                            drive.runVelocity(new ChassisVelocities(0.0, 0.0, speed));
                        }, drive)),

                // Measurement sequence
                Commands.sequence(
                        // Wait for modules to fully orient before starting measurement
                        Commands.waitSeconds(1.0),

                        // Record starting measurement
                        Commands.runOnce(() -> {
                            state.positions = drive.getWheelRadiusCharacterizationPositions();
                            state.lastAngle = drive.getRotation();
                            state.gyroDelta = 0.0;
                        }),

                        // Update gyro delta
                        Commands.run(() -> {
                            var rotation = drive.getRotation();
                            state.gyroDelta += Math.abs(rotation.minus(state.lastAngle).getRadians());
                            state.lastAngle = rotation;
                        })

                                // When cancelled, calculate and print results
                                .finallyDo(() -> {
                                    double[] positions = drive.getWheelRadiusCharacterizationPositions();
                                    double wheelDelta = 0.0;
                                    for (int i = 0; i < 4; i++) {
                                        wheelDelta += Math.abs(positions[i] - state.positions[i]) / 4.0;
                                    }
                                    double wheelRadius = (state.gyroDelta * drive.getDriveBaseRadius()) / wheelDelta;

                                    NumberFormat formatter = new DecimalFormat("#0.000");
                                    System.out.println("********** Wheel Radius Characterization Results **********");
                                    System.out.println("\tWheel Delta: " + formatter.format(wheelDelta) + " radians");
                                    System.out.println("\tGyro Delta: " + formatter.format(state.gyroDelta) + " radians");
                                    System.out.println("\tWheel Radius: " + formatter.format(wheelRadius) + " meters, "
                                            + formatter.format(Units.metersToInches(wheelRadius)) + " inches");
                                })));
    }

    private static class WheelRadiusCharacterizationState {
        double[] positions = new double[4];
        Rotation2d lastAngle = Rotation2d.ZERO;
        double gyroDelta = 0.0;
    }
}
