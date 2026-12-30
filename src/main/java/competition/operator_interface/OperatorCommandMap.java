package competition.operator_interface;

import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;

import org.littletonrobotics.junction.networktables.LoggedNetworkChooser;

import org.wpilib.command2.CommandScheduler;

import xbot.common.subsystems.autonomous.SetAutonomousCommand;

@Singleton
public class OperatorCommandMap {

    @Inject
    public OperatorCommandMap() {
    }

    @Inject
    public void setupOperatorCommands(OperatorInterface operatorInterface) {
    }

    @Inject
    public void setupDriveCommands(OperatorInterface operatorInterface) {
    }

    @Inject
    public void setupOperatorGamepad(OperatorInterface operatorInterface) {
    }

    @Inject
    public void setupDebugGamepad(OperatorInterface operatorInterface) {
    }

    @Inject
    public void setupAutoCommands(Provider<SetAutonomousCommand> setAutonomousCommandProvider) {
        var autoChooser = new LoggedNetworkChooser<SetAutonomousCommand>("Auto Chooser");
        // example code below:
        // autoChooser.addDefaultOption("default command", defaultCommand);

        // var moveAcrossField = setAutonomousCommandProvider.get();
        // moveAcrossField.setAutoCommand(AutoBuilder.buildAuto("yourAuto"));
        // autoChooser.addOption("Your auto name", moveAcrossField);

        autoChooser.onChange(setAutonomousCommand -> {
            if (setAutonomousCommand != null) {
                CommandScheduler.getInstance().schedule(setAutonomousCommand);
            }
        });
    }
}
