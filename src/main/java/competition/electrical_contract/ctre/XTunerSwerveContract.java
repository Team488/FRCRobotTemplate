package competition.electrical_contract.ctre;

import com.ctre.phoenix6.configs.CANcoderConfiguration;
import com.ctre.phoenix6.configs.TalonFXConfiguration;
import com.ctre.phoenix6.swerve.SwerveDrivetrainConstants;
import com.ctre.phoenix6.swerve.SwerveModuleConstants;

import org.wpilib.units.measure.Distance;
import org.wpilib.units.measure.LinearVelocity;

/**
 * The constants a CTRE Phoenix 6 swerve drivetrain is built from, as produced by the Tuner X Swerve Project Generator.
 *
 * <p>
 * This is deliberately separate from the xbot swerve contract ({@code ElectricalContract} /
 * {@code XSwerveModuleWiringContract}): the CTRE drive owns its own devices and is configured from Tuner X output,
 * while the xbot drive keeps using the electrical contract. Swap which Tuner set is used by changing the binding in
 * {@code CommonModule}.
 */
public interface XTunerSwerveContract {

    SwerveDrivetrainConstants getDrivetrainConstants();

    SwerveModuleConstants<TalonFXConfiguration, TalonFXConfiguration, CANcoderConfiguration> getFrontLeft();

    SwerveModuleConstants<TalonFXConfiguration, TalonFXConfiguration, CANcoderConfiguration> getFrontRight();

    SwerveModuleConstants<TalonFXConfiguration, TalonFXConfiguration, CANcoderConfiguration> getBackLeft();

    SwerveModuleConstants<TalonFXConfiguration, TalonFXConfiguration, CANcoderConfiguration> getBackRight();

    /** Measured robot speed at 12 V applied output (NOT the desired driver max speed). */
    LinearVelocity getSpeedAt12Volts();

    /** Distance from the robot center to the furthest module. */
    Distance getDriveBaseRadius();

    /** All four modules, in FL, FR, BL, BR order. */
    @SuppressWarnings("unchecked")
    default SwerveModuleConstants<TalonFXConfiguration, TalonFXConfiguration, CANcoderConfiguration>[] getModules() {
        return new SwerveModuleConstants[] { getFrontLeft(), getFrontRight(), getBackLeft(), getBackRight() };
    }
}
