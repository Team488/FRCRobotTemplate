package competition.injection.modules;

import javax.inject.Singleton;

import dagger.Binds;
import dagger.Module;

import xbot.common.subsystems.pose.SimulatedPositionSupplier;

import competition.simulation.BaseSimulator;
import competition.simulation.MapleSimulator;

/** Provides the physics-backed simulator used by the simulation component. */
@Module
public abstract class MapleSimulatorModule {
    @Binds
    @Singleton
    public abstract BaseSimulator getSimulator(MapleSimulator impl);

    @Binds
    @Singleton
    public abstract SimulatedPositionSupplier getSimulatedPositionSupplier(BaseSimulator impl);
}
