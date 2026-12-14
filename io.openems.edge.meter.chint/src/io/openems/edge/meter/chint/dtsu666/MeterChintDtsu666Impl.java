package io.openems.edge.meter.chint.dtsu666;

import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.DIRECT_1_TO_1;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_1;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_2;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_3;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE;
import static org.osgi.service.component.annotations.ReferenceCardinality.MANDATORY;
import static org.osgi.service.component.annotations.ReferencePolicy.STATIC;
import static org.osgi.service.component.annotations.ReferencePolicyOption.GREEDY;

import java.util.List;

import org.osgi.service.component.ComponentContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.metatype.annotations.Designate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.openems.common.channel.AccessMode;
import io.openems.common.exceptions.OpenemsException;
import io.openems.common.referencetarget.GenerateTargetsFromReferences;
import io.openems.common.types.MeterType;
import io.openems.edge.bridge.modbus.api.AbstractOpenemsModbusComponent;
import io.openems.edge.bridge.modbus.api.BridgeModbus;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.api.ModbusProtocol;
import io.openems.edge.bridge.modbus.api.element.FloatDoublewordElement;
import io.openems.edge.bridge.modbus.api.element.UnsignedWordElement;
import io.openems.edge.bridge.modbus.api.task.FC3ReadRegistersTask;
import io.openems.edge.bridge.modbus.api.task.FC4ReadInputRegistersTask;
import io.openems.edge.bridge.modbus.api.task.Task.ExecuteState;
import io.openems.edge.common.channel.DoubleReadChannel;
import io.openems.edge.common.channel.LongReadChannel;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.modbusslave.ModbusSlave;
import io.openems.edge.common.modbusslave.ModbusSlaveNatureTable;
import io.openems.edge.common.modbusslave.ModbusSlaveTable;
import io.openems.edge.common.taskmanager.Priority;
import io.openems.edge.common.type.Phase.SinglePhase;
import io.openems.edge.meter.api.ElectricityMeter;
import io.openems.edge.meter.api.PhaseRotation;

@Designate(ocd = Config.class, factory = true)
@Component(//
		name = "Meter.Chint.DTSU666", //
		immediate = true, //
		configurationPolicy = ConfigurationPolicy.REQUIRE //
)
@GenerateTargetsFromReferences("Modbus")
public class MeterChintDtsu666Impl extends AbstractOpenemsModbusComponent
		implements MeterChintDtsu666, ElectricityMeter, ModbusComponent, OpenemsComponent, ModbusSlave {

	private static final int CT_RATIO_DIRECT = 1;
	private static final double PT_RATIO_DIRECT = 1.0;
	/** IrAt range per the Chint DTSU666 manual, Table 11. */
	private static final int CT_RATIO_MIN = 1;
	private static final int CT_RATIO_MAX = 9999;
	/** UrAt range (raw, x 0.1): 0.1-999.9. */
	private static final int UR_AT_MIN = 1;
	private static final int UR_AT_MAX = 9999;

	/**
	 * With ratio source METER, the ratio registers are re-read after this many
	 * energy (low-priority) reads. In between, the ratio task is removed so energy
	 * keeps its normal update rate.
	 */
	private static final int DEFAULT_RATIO_REREAD_INTERVAL = 100;

	/**
	 * With ratio source METER, the ratio registers are no longer read after this
	 * many consecutive failed reads (Modbus error or exception, e.g. a unit that
	 * does not answer FC3 at 0x0006). The last good ratio is kept; if there never
	 * was one, current, voltage and power stay unpublished.
	 */
	protected static final int MAX_CONSECUTIVE_RATIO_READ_FAILURES = 3;

	private final Logger log = LoggerFactory.getLogger(MeterChintDtsu666Impl.class);

	private Config config;

	private int ratioReReadInterval = DEFAULT_RATIO_REREAD_INTERVAL;

	/** Last good CT ratio; null while unknown. */
	private Integer lastCtRatio = null;
	/** Last good PT ratio; null while unknown. */
	private Double lastPtRatio = null;

	private ModbusProtocol modbusProtocol = null;
	private FC3ReadRegistersTask ratioTask = null;
	private boolean ratioTaskActive = false;
	private int lowReadsSinceRatioRead = 0;
	private int consecutiveRatioReadFailures = 0;
	private boolean ratioReadStopped = false;

	@Override
	@Reference(//
			policy = STATIC, policyOption = GREEDY, cardinality = MANDATORY, //
			target = "(&(id=${config.modbus_id})(enabled=true))")
	protected void setModbus(BridgeModbus modbus) {
		super.setModbus(modbus);
	}

	public MeterChintDtsu666Impl() {
		super(//
				OpenemsComponent.ChannelId.values(), //
				ModbusComponent.ChannelId.values(), //
				ElectricityMeter.ChannelId.values(), //
				MeterChintDtsu666.ChannelId.values() //
		);

		ElectricityMeter.calculateAverageVoltageFromPhases(this);
		ElectricityMeter.calculateSumCurrentFromPhases(this);
	}

	/**
	 * Sets after how many energy reads the ratio registers are re-read (ratio
	 * source METER). For tests.
	 *
	 * @param interval number of low-priority energy reads
	 */
	void setRatioReReadInterval(int interval) {
		this.ratioReReadInterval = interval;
	}

	@Activate
	private void activate(ComponentContext context, Config config) throws OpenemsException {
		this.config = config;
		super.activate(context, config.id(), config.alias(), config.enabled(), config.modbusUnitId());
	}

	@Override
	@Deactivate
	protected void deactivate() {
		super.deactivate();
	}

	@Override
	public MeterType getMeterType() {
		return this.config.type();
	}

	@Override
	public PhaseRotation getPhaseRotation() {
		return this.config.phaseRotation();
	}

	/**
	 * True if no CT/PT scaling can ever apply: ratio source CONFIG with CT ratio 1
	 * and PT ratio 1.0. The driver then uses exactly the register-to-channel
	 * mapping it had before CT/PT support, so existing direct-connect meters read
	 * byte-for-byte as before.
	 *
	 * @return true for a plain direct-connect configuration
	 */
	private boolean isPlainDirectConnect() {
		return this.config.ratioSource() == RatioSource.CONFIG //
				&& this.config.ctRatio() == CT_RATIO_DIRECT //
				&& this.config.ptRatio() == PT_RATIO_DIRECT;
	}

	@Override
	protected ModbusProtocol defineModbusProtocol() {
		this.lastCtRatio = null;
		this.lastPtRatio = null;
		this.ratioTask = null;
		this.ratioTaskActive = false;
		this.lowReadsSinceRatioRead = 0;
		this.consecutiveRatioReadFailures = 0;
		this.ratioReadStopped = false;

		if (this.isPlainDirectConnect()) {
			this.modbusProtocol = this.defineDirectModbusProtocol();
			this.lastCtRatio = CT_RATIO_DIRECT;
			this.lastPtRatio = PT_RATIO_DIRECT;
			this._setCtRatio(this.lastCtRatio);
			this._setPtRatio(this.lastPtRatio);
		} else {
			this.modbusProtocol = this.defineScaledModbusProtocol();
		}
		return this.modbusProtocol;
	}

	/**
	 * The register map without CT/PT scaling, unchanged from before CT/PT support.
	 *
	 * @return the {@link ModbusProtocol}
	 */
	private ModbusProtocol defineDirectModbusProtocol() {
		final var phaseRotation = this.getPhaseRotation();
		final var invert = this.config.invert();
		final var modbusProtocol = new ModbusProtocol(this, //
				new FC4ReadInputRegistersTask(0x2006, Priority.HIGH, //
						m(phaseRotation.channelVoltageL1(), new FloatDoublewordElement(0x2006), SCALE_FACTOR_2), //
						m(phaseRotation.channelVoltageL2(), new FloatDoublewordElement(0x2008), SCALE_FACTOR_2), //
						m(phaseRotation.channelVoltageL3(), new FloatDoublewordElement(0x200A), SCALE_FACTOR_2), //
						m(phaseRotation.channelCurrentL1(), new FloatDoublewordElement(0x200C), DIRECT_1_TO_1), //
						m(phaseRotation.channelCurrentL2(), new FloatDoublewordElement(0x200E), DIRECT_1_TO_1), //
						m(phaseRotation.channelCurrentL3(), new FloatDoublewordElement(0x2010), DIRECT_1_TO_1), //
						m(ElectricityMeter.ChannelId.ACTIVE_POWER, new FloatDoublewordElement(0x2012),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(phaseRotation.channelActivePowerL1(), new FloatDoublewordElement(0x2014),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(phaseRotation.channelActivePowerL2(), new FloatDoublewordElement(0x2016),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(phaseRotation.channelActivePowerL3(), new FloatDoublewordElement(0x2018),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(ElectricityMeter.ChannelId.REACTIVE_POWER, new FloatDoublewordElement(0x201A),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(this.reactivePowerChannel(SinglePhase.L1), new FloatDoublewordElement(0x201C),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(this.reactivePowerChannel(SinglePhase.L2), new FloatDoublewordElement(0x201E),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(this.reactivePowerChannel(SinglePhase.L3), new FloatDoublewordElement(0x2020),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert))), //
				this.powerFactorTask(), //
				this.frequencyTask());

		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
				m(this.energyChannel(), new FloatDoublewordElement(0x4000), SCALE_FACTOR_3)));
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x1028, Priority.LOW, //
				m(this.exportEnergyChannel(), new FloatDoublewordElement(0x1028), SCALE_FACTOR_3)));

		return modbusProtocol;
	}

	/**
	 * The register map with CT/PT scaling: the 0x2000 block holds SECONDARY-side
	 * values, which are read into METER_* channels and scaled in
	 * {@link #applyRatio(ScaledChannel)}.
	 *
	 * @return the {@link ModbusProtocol}
	 */
	private ModbusProtocol defineScaledModbusProtocol() {
		final var invert = this.config.invert();
		final var modbusProtocol = new ModbusProtocol(this, //
				new FC4ReadInputRegistersTask(0x2006, Priority.HIGH, //
						m(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L1, new FloatDoublewordElement(0x2006),
								SCALE_FACTOR_2), //
						m(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L2, new FloatDoublewordElement(0x2008),
								SCALE_FACTOR_2), //
						m(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L3, new FloatDoublewordElement(0x200A),
								SCALE_FACTOR_2), //
						m(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, new FloatDoublewordElement(0x200C),
								DIRECT_1_TO_1), //
						m(MeterChintDtsu666.ChannelId.METER_CURRENT_L2, new FloatDoublewordElement(0x200E),
								DIRECT_1_TO_1), //
						m(MeterChintDtsu666.ChannelId.METER_CURRENT_L3, new FloatDoublewordElement(0x2010),
								DIRECT_1_TO_1), //
						m(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER, new FloatDoublewordElement(0x2012),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L1, new FloatDoublewordElement(0x2014),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L2, new FloatDoublewordElement(0x2016),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L3, new FloatDoublewordElement(0x2018),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER, new FloatDoublewordElement(0x201A),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L1, new FloatDoublewordElement(0x201C),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L2, new FloatDoublewordElement(0x201E),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert)), //
						m(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L3, new FloatDoublewordElement(0x2020),
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert))), //
				this.powerFactorTask(), //
				this.frequencyTask(), //
				new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
						m(MeterChintDtsu666.ChannelId.METER_ACTIVE_ENERGY, new FloatDoublewordElement(0x4000),
								SCALE_FACTOR_3)));

		if (this.config.ratioSource() == RatioSource.METER) {
			// CT ratio (IrAt) and PT ratio (UrAt, x 0.1) holding registers, FC3 per the
			// Chint DTSU666 user manual, Table 11. Read at start, then re-read rarely.
			this.ratioTask = new FC3ReadRegistersTask(this::onRatioTaskExecuted, 0x0006, Priority.LOW, //
					m(MeterChintDtsu666.ChannelId.IR_AT, new UnsignedWordElement(0x0006)), //
					m(MeterChintDtsu666.ChannelId.UR_AT, new UnsignedWordElement(0x0007)));
			modbusProtocol.addTask(this.ratioTask);
			this.ratioTaskActive = true;
		}
		// Added after the ratio task, so the first ratio read still happens in the
		// second cycle.
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x1028, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, new FloatDoublewordElement(0x1028),
						SCALE_FACTOR_3)));

		if (this.config.ratioSource() == RatioSource.METER) {
			this.getIrAtChannel().onSetNextValue(value -> this.onRatioRegisterUpdate());
			this.getUrAtChannel().onSetNextValue(value -> this.onRatioRegisterUpdate());
		} else {
			this.lastCtRatio = validCtRatio(this.config.ctRatio());
			this.lastPtRatio = validPtRatio(this.config.ptRatio());
			if (this.lastCtRatio == null || this.lastPtRatio == null) {
				this.logWarn(this.log, "Invalid CT ratio [" + this.config.ctRatio() + "] or PT ratio ["
						+ this.config.ptRatio() + "] in configuration; not publishing current, voltage or power");
			}
		}
		this._setCtRatio(this.lastCtRatio);
		this._setPtRatio(this.lastPtRatio);

		this.setUpdatedChannels();
		return modbusProtocol;
	}

	private FC4ReadInputRegistersTask powerFactorTask() {
		return new FC4ReadInputRegistersTask(0x202A, Priority.HIGH, //
				m(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, new FloatDoublewordElement(0x202A), DIRECT_1_TO_1), //
				m(this.powerFactorChannel(SinglePhase.L1), new FloatDoublewordElement(0x202C), DIRECT_1_TO_1), //
				m(this.powerFactorChannel(SinglePhase.L2), new FloatDoublewordElement(0x202E), DIRECT_1_TO_1), //
				m(this.powerFactorChannel(SinglePhase.L3), new FloatDoublewordElement(0x2030), DIRECT_1_TO_1));
	}

	/**
	 * Gets the reactive power channel for a meter terminal after applying the
	 * {@link PhaseRotation}. {@link PhaseRotation} has no helper for reactive
	 * power.
	 *
	 * @param meterPhase the phase as wired at the meter
	 * @return the {@link ElectricityMeter.ChannelId}
	 */
	private ElectricityMeter.ChannelId reactivePowerChannel(SinglePhase meterPhase) {
		return switch (this.getPhaseRotation().get(meterPhase)) {
		case L1 -> ElectricityMeter.ChannelId.REACTIVE_POWER_L1;
		case L2 -> ElectricityMeter.ChannelId.REACTIVE_POWER_L2;
		case L3 -> ElectricityMeter.ChannelId.REACTIVE_POWER_L3;
		};
	}

	/**
	 * Gets the power factor channel for a meter terminal after applying the
	 * {@link PhaseRotation}.
	 *
	 * @param meterPhase the phase as wired at the meter
	 * @return the {@link MeterChintDtsu666.ChannelId}
	 */
	private MeterChintDtsu666.ChannelId powerFactorChannel(SinglePhase meterPhase) {
		return switch (this.getPhaseRotation().get(meterPhase)) {
		case L1 -> MeterChintDtsu666.ChannelId.POWER_FACTOR_L1;
		case L2 -> MeterChintDtsu666.ChannelId.POWER_FACTOR_L2;
		case L3 -> MeterChintDtsu666.ChannelId.POWER_FACTOR_L3;
		};
	}

	private FC4ReadInputRegistersTask frequencyTask() {
		return new FC4ReadInputRegistersTask(0x2044, Priority.HIGH, //
				m(ElectricityMeter.ChannelId.FREQUENCY, new FloatDoublewordElement(0x2044), SCALE_FACTOR_1));
	}

	private ElectricityMeter.ChannelId energyChannel() {
		return this.config.invert() //
				? ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY //
				: ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY;
	}

	/**
	 * The channel for export (reverse) energy: always the opposite of
	 * {@link #energyChannel()}.
	 *
	 * @return the {@link ElectricityMeter.ChannelId}
	 */
	private ElectricityMeter.ChannelId exportEnergyChannel() {
		return this.config.invert() //
				? ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY //
				: ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY;
	}

	private enum Scaling {
		/** Multiply by PT ratio. */
		VOLTAGE,
		/** Multiply by CT ratio. */
		CURRENT,
		/** Multiply by CT ratio x PT ratio. */
		POWER;
	}

	private record ScaledChannel(MeterChintDtsu666.ChannelId source, ElectricityMeter.ChannelId target,
			Scaling scaling) {
	}

	private List<ScaledChannel> scaledChannels = List.of();

	/**
	 * Registers the listeners that keep the scaled {@link ElectricityMeter}
	 * channels up to date. Mirrors the KDK 2PUCT pattern
	 * ({@code MeterKdk2puctImpl.setUpdatedCurrentAndPowerChannels()}).
	 */
	private void setUpdatedChannels() {
		final var phaseRotation = this.getPhaseRotation();
		this.scaledChannels = List.of(//
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L1, phaseRotation.channelVoltageL1(),
						Scaling.VOLTAGE), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L2, phaseRotation.channelVoltageL2(),
						Scaling.VOLTAGE), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_VOLTAGE_L3, phaseRotation.channelVoltageL3(),
						Scaling.VOLTAGE), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_CURRENT_L1, phaseRotation.channelCurrentL1(),
						Scaling.CURRENT), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_CURRENT_L2, phaseRotation.channelCurrentL2(),
						Scaling.CURRENT), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_CURRENT_L3, phaseRotation.channelCurrentL3(),
						Scaling.CURRENT), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER,
						ElectricityMeter.ChannelId.ACTIVE_POWER, Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L1,
						phaseRotation.channelActivePowerL1(), Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L2,
						phaseRotation.channelActivePowerL2(), Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_ACTIVE_POWER_L3,
						phaseRotation.channelActivePowerL3(), Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER,
						ElectricityMeter.ChannelId.REACTIVE_POWER, Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L1,
						this.reactivePowerChannel(SinglePhase.L1), Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L2,
						this.reactivePowerChannel(SinglePhase.L2), Scaling.POWER), //
				new ScaledChannel(MeterChintDtsu666.ChannelId.METER_REACTIVE_POWER_L3,
						this.reactivePowerChannel(SinglePhase.L3), Scaling.POWER));

		for (var scaledChannel : this.scaledChannels) {
			DoubleReadChannel source = this.channel(scaledChannel.source());
			source.onSetNextValue(value -> this.applyRatio(scaledChannel));
		}

		LongReadChannel energy = this.channel(MeterChintDtsu666.ChannelId.METER_ACTIVE_ENERGY);
		energy.onSetNextValue(value -> {
			this.applyEnergy();
			this.onLowPriorityRead();
		});
		LongReadChannel exportEnergy = this.channel(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY);
		exportEnergy.onSetNextValue(value -> this.applyEnergy());
	}

	/**
	 * Called after each execution of the ratio task (ratio source METER). Counts
	 * consecutive failed reads; after
	 * {@link #MAX_CONSECUTIVE_RATIO_READ_FAILURES} the ratio task is removed for
	 * good, so a meter that does not answer the ratio read is not polled with
	 * failing reads forever.
	 *
	 * @param state the {@link ExecuteState} of the ratio task
	 */
	private void onRatioTaskExecuted(ExecuteState state) {
		if (this.ratioReadStopped) {
			return;
		}
		if (state instanceof ExecuteState.Ok) {
			this.consecutiveRatioReadFailures = 0;
		} else if (state instanceof ExecuteState.Error) {
			this.consecutiveRatioReadFailures++;
			if (this.consecutiveRatioReadFailures >= MAX_CONSECUTIVE_RATIO_READ_FAILURES) {
				this.stopRatioRead();
			}
		}
	}

	private void stopRatioRead() {
		this.ratioReadStopped = true;
		if (this.ratioTaskActive && this.modbusProtocol != null) {
			this.modbusProtocol.removeTask(this.ratioTask);
		}
		this.ratioTaskActive = false;
		this.logWarn(this.log, "CT/PT ratio registers 0x0006/0x0007 (FC3) failed " //
				+ this.consecutiveRatioReadFailures + " times in a row; not reading them again. " //
				+ (this.lastCtRatio != null && this.lastPtRatio != null //
						? "Keeping CT ratio [" + this.lastCtRatio + "], PT ratio [" + this.lastPtRatio + "]" //
						: "No ratio was ever read; not publishing current, voltage or power") //
				+ ". Use ratio source CONFIG for this meter.");
	}

	/**
	 * True once the ratio read was stopped after too many failed reads. For tests.
	 *
	 * @return true if the ratio registers are no longer read
	 */
	boolean isRatioReadStopped() {
		return this.ratioReadStopped;
	}

	/**
	 * Called when IrAt or UrAt got a new value (ratio source METER). Updates the
	 * ratios; after a fully valid read the ratio task is removed until the next
	 * re-read is due.
	 */
	private void onRatioRegisterUpdate() {
		if (this.ratioReadStopped) {
			// Ignore a late read (or invalidation) after the ratio read was stopped
			return;
		}
		var irAt = this.getIrAtChannel().getNextValue().get();
		var urAt = this.getUrAtChannel().getNextValue().get();
		this.lastCtRatio = nextCtRatio(irAt, this.lastCtRatio);
		this.lastPtRatio = nextPtRatio(urAt, this.lastPtRatio);
		this._setCtRatio(this.lastCtRatio);
		this._setPtRatio(this.lastPtRatio);
		this.applyAllRatios();

		var readOk = ctRatioFromRegister(irAt) != null && ptRatioFromRegister(urAt) != null;
		if (readOk && this.ratioTaskActive && this.modbusProtocol != null) {
			this.modbusProtocol.removeTask(this.ratioTask);
			this.ratioTaskActive = false;
			this.lowReadsSinceRatioRead = 0;
		}
	}

	/**
	 * Counts low-priority (energy) reads and adds the ratio task back once a
	 * re-read is due (ratio source METER only).
	 */
	private void onLowPriorityRead() {
		if (this.ratioTask == null || this.ratioTaskActive || this.ratioReadStopped || this.modbusProtocol == null) {
			return;
		}
		this.lowReadsSinceRatioRead++;
		if (this.lowReadsSinceRatioRead >= this.ratioReReadInterval) {
			this.modbusProtocol.addTask(this.ratioTask);
			this.ratioTaskActive = true;
			this.lowReadsSinceRatioRead = 0;
		}
	}

	/**
	 * Converts a raw IrAt register value to a CT ratio.
	 *
	 * @param irAt the raw IrAt value; may be null
	 * @return the CT ratio; 1 for 0 (direct connection); null if irAt is null or
	 *         outside 0-9999 (treated as a failed read)
	 */
	protected static Integer ctRatioFromRegister(Integer irAt) {
		if (irAt == null) {
			return null;
		}
		if (irAt == 0) {
			return CT_RATIO_DIRECT;
		}
		return validCtRatio(irAt);
	}

	/**
	 * Converts a raw UrAt register value (x 0.1) to a PT ratio.
	 *
	 * @param urAt the raw UrAt value; may be null
	 * @return the PT ratio; 1.0 for 0 (direct connection); null if urAt is null or
	 *         outside 0-9999 (treated as a failed read)
	 */
	protected static Double ptRatioFromRegister(Integer urAt) {
		if (urAt == null) {
			return null;
		}
		if (urAt == 0) {
			return PT_RATIO_DIRECT;
		}
		if (urAt < UR_AT_MIN || urAt > UR_AT_MAX) {
			return null;
		}
		return urAt / 10.0;
	}

	/**
	 * Calculates the next effective CT ratio from a raw IrAt register value.
	 *
	 * @param irAt the raw IrAt value; null if the read failed or has not happened
	 * @param last the last good CT ratio; null if none was read yet
	 * @return the new CT ratio, or {@code last} if the read failed or was out of
	 *         range
	 */
	protected static Integer nextCtRatio(Integer irAt, Integer last) {
		var ratio = ctRatioFromRegister(irAt);
		return ratio != null ? ratio : last;
	}

	/**
	 * Calculates the next effective PT ratio from a raw UrAt register value.
	 *
	 * @param urAt the raw UrAt value; null if the read failed or has not happened
	 * @param last the last good PT ratio; null if none was read yet
	 * @return the new PT ratio, or {@code last} if the read failed or was out of
	 *         range
	 */
	protected static Double nextPtRatio(Integer urAt, Double last) {
		var ratio = ptRatioFromRegister(urAt);
		return ratio != null ? ratio : last;
	}

	private static Integer validCtRatio(int ctRatio) {
		return ctRatio >= CT_RATIO_MIN && ctRatio <= CT_RATIO_MAX ? ctRatio : null;
	}

	private static Double validPtRatio(double ptRatio) {
		return ptRatio >= UR_AT_MIN / 10.0 && ptRatio <= UR_AT_MAX / 10.0 ? ptRatio : null;
	}

	private void applyAllRatios() {
		for (var scaledChannel : this.scaledChannels) {
			this.applyRatio(scaledChannel);
		}
		this.applyEnergy();
	}

	/**
	 * Calculates the primary-side value of one channel and sets it on the
	 * {@link ElectricityMeter} target channel. Publishes nothing (null) while a
	 * ratio is unknown.
	 *
	 * @param scaledChannel the source/target mapping
	 */
	private void applyRatio(ScaledChannel scaledChannel) {
		DoubleReadChannel source = this.channel(scaledChannel.source());
		var value = source.getNextValue().get();
		var ct = this.lastCtRatio;
		var pt = this.lastPtRatio;
		Integer result = null;
		if (value != null && ct != null && pt != null) {
			var factor = switch (scaledChannel.scaling()) {
			case VOLTAGE -> pt;
			case CURRENT -> (double) ct;
			case POWER -> ct * pt;
			};
			// Scale the unrounded secondary value, then round once.
			var rounded = Math.round(value * factor);
			if (rounded > Integer.MAX_VALUE || rounded < Integer.MIN_VALUE) {
				this.logWarn(this.log, "Scaled value out of range for [" + scaledChannel.target().id() + "]: "
						+ value + " x " + factor + "; publishing nothing");
			} else {
				result = (int) rounded;
			}
		}
		this.channel(scaledChannel.target()).setNextValue(result);
	}

	/**
	 * Publishes the 0x4000 import and 0x1028 export energy only while CT x PT = 1.
	 */
	private void applyEnergy() {
		// TODO(microgrid-gateway#136): it is not yet known whether 0x4000 and 0x1028
		// hold primary- or secondary-side energy. Until the bench test settles it,
		// energy is published only while CT x PT = 1 and is null otherwise, so a CT
		// site never reports energy that may be 60x too low. If they turn out to be
		// secondary, multiply by CT_RATIO x PT_RATIO here like active power.
		this.applyEnergy(MeterChintDtsu666.ChannelId.METER_ACTIVE_ENERGY, this.energyChannel());
		this.applyEnergy(MeterChintDtsu666.ChannelId.METER_ACTIVE_EXPORT_ENERGY, this.exportEnergyChannel());
	}

	private void applyEnergy(MeterChintDtsu666.ChannelId sourceId, ElectricityMeter.ChannelId target) {
		LongReadChannel source = this.channel(sourceId);
		var value = source.getNextValue().get();
		var ct = this.lastCtRatio;
		var pt = this.lastPtRatio;
		Long result = null;
		if (value != null && ct != null && pt != null && ct * pt == 1.0) {
			result = value;
		}
		this.channel(target).setNextValue(result);
	}

	@Override
	public String debugLog() {
		return "L:" + this.getActivePower().asString();
	}

	@Override
	public ModbusSlaveTable getModbusSlaveTable(AccessMode accessMode) {
		return new ModbusSlaveTable(//
				OpenemsComponent.getModbusSlaveNatureTable(accessMode), //
				ElectricityMeter.getModbusSlaveNatureTable(accessMode), //
				MeterChintDtsu666.getModbusSlaveNatureTable(accessMode), //
				ModbusSlaveNatureTable.of(MeterChintDtsu666Impl.class, accessMode, 100) //
						.build() //
		);
	}
}
