package competition.auto.pathplanner;

import java.io.IOException;

import javax.inject.Inject;
import javax.inject.Singleton;

import com.pathplanner.lib.auto.AutoBuilder;
import com.pathplanner.lib.commands.FollowPathCommand;
import com.pathplanner.lib.config.PIDConstants;
import com.pathplanner.lib.config.RobotConfig;
import com.pathplanner.lib.controllers.PPHolonomicDriveController;
import org.json.simple.parser.ParseException;

import org.wpilib.command2.CommandScheduler;
import org.wpilib.driverstation.Alliance;
import org.wpilib.driverstation.MatchState;

import competition.subsystems.drive.DriveSubsystem;
import competition.subsystems.pose.PoseSubsystem;

@Singleton
public class ConfigurePathPlannerLib {
    private final PoseSubsystem pose;
    private final DriveSubsystem drive;

    @Inject
    public ConfigurePathPlannerLib(PoseSubsystem pose, DriveSubsystem drive) {
        this.pose = pose;
        this.drive = drive;
    }

    /**
     * Configures AutoBuilder. Must run before building any autos, and any NamedCommands must be registered before autos are
     * built.
     */
    public void configure() {
        // TODO: tune these for the robot.
        var controller = new PPHolonomicDriveController(new PIDConstants(5.0, 0.0, 0.0), new PIDConstants(5.0, 0.0, 0.0));

        AutoBuilder.configure(pose::getCurrentPose2d, pose::setCurrentPoseInMeters, drive::getRobotRelativeSpeeds, drive::driveWithChassisVelocities,
                controller, loadRobotConfig(), () -> MatchState.getAlliance().orElse(Alliance.BLUE) == Alliance.RED, drive);

        // Load PathPlanner's classes now so the first auto doesn't start with a delay.
        CommandScheduler.getInstance().schedule(FollowPathCommand.warmupCommand());
    }

    private static RobotConfig loadRobotConfig() {
        try {
            return RobotConfig.fromGUISettings();
        } catch (IOException | ParseException e) {
            throw new IllegalStateException("Could not load src/main/deploy/pathplanner/settings.json", e);
        }
    }
}
