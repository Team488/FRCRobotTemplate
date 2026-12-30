package competition.operator_interface;

import javax.inject.Inject;
import javax.inject.Singleton;

import com.pathplanner.lib.auto.AutoBuilder;

import org.wpilib.tunable.Tunables;

import xbot.common.subsystems.autonomous.AutonomousCommandSelector;

import competition.auto.pathplanner.ConfigurePathPlannerLib;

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
    public void setupAutoCommands(ConfigurePathPlannerLib pathPlanner, AutonomousCommandSelector autonomousCommandSelector) {
        pathPlanner.configure();

        var autoChooser = AutoBuilder.buildAutoChooser();

        Tunables.publish("Auto Routine", autoChooser);
        autonomousCommandSelector.setCurrentAutonomousCommandSupplier(autoChooser::getSelected);
    }
}
