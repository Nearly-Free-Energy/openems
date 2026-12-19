package io.openems.edge.meter.chint.dtsu666;

import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.DIRECT_1_TO_1;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.MULTIPLY;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_1;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_2;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_3;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_MINUS_1;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE;
import static io.openems.edge.bridge.modbus.api.ElementToChannelConverter.chain;
import static io.openems.edge.common.type.Phase.SinglePhase.L1;
import static io.openems.edge.common.type.Phase.SinglePhase.L2;
import static io.openems.edge.common.type.Phase.SinglePhase.L3;
import static org.osgi.service.component.annotations.ReferenceCardinality.MANDATORY;
import static org.osgi.service.component.annotations.ReferencePolicy.STATIC;
import static org.osgi.service.component.annotations.ReferencePolicyOption.GREEDY;

import org.osgi.service.component.ComponentContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.metatype.annotations.Designate;

import io.openems.common.channel.AccessMode;
import io.openems.common.exceptions.OpenemsException;
import io.openems.common.referencetarget.GenerateTargetsFromReferences;
import io.openems.common.types.MeterType;
import io.openems.edge.bridge.modbus.api.AbstractOpenemsModbusComponent;
import io.openems.edge.bridge.modbus.api.BridgeModbus;
import io.openems.edge.bridge.modbus.api.ElementToChannelConverter;
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.api.ModbusProtocol;
import io.openems.edge.bridge.modbus.api.element.DummyRegisterElement;
import io.openems.edge.bridge.modbus.api.element.FloatDoublewordElement;
import io.openems.edge.bridge.modbus.api.element.SignedWordElement;
import io.openems.edge.bridge.modbus.api.task.FC3ReadRegistersTask;
import io.openems.edge.bridge.modbus.api.task.FC4ReadInputRegistersTask;
import io.openems.edge.common.channel.IntegerReadChannel;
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

	private Config config;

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

		// Warn when the meter's own settings do not match what this driver expects.
		final IntegerReadChannel meterCtRatio = this.channel(MeterChintDtsu666.ChannelId.METER_CT_RATIO);
		meterCtRatio.onSetNextValue(value -> this.channel(MeterChintDtsu666.ChannelId.CT_RATIO_MISMATCH)
				.setNextValue(value.isDefined() && this.config != null && value.get() != this.config.ctRatio()));
		final IntegerReadChannel meterWiringMode = this.channel(MeterChintDtsu666.ChannelId.METER_WIRING_MODE);
		meterWiringMode.onSetNextValue(value -> this.channel(MeterChintDtsu666.ChannelId.WIRING_MODE_NOT_FOUR_WIRE)
				.setNextValue(value.isDefined() && value.get() != 0));
	}

	@Activate
	private void activate(ComponentContext context, Config config) throws OpenemsException {
		if (config.ctRatio() < 1) {
			throw new OpenemsException("ctRatio must be 1 or more, but is " + config.ctRatio());
		}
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

	@Override
	protected ModbusProtocol defineModbusProtocol() {
		final var phaseRotation = this.getPhaseRotation();
		// The meter sends secondary-side values; the CT ratio makes them primary-side.
		final var current = MULTIPLY(this.config.ctRatio());
		final var power = chain(SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(this.config.invert()), current);
		final var energy = chain(SCALE_FACTOR_3, current);
		// Apparent power is never negative, so it is not inverted.
		final var apparent = chain(SCALE_FACTOR_MINUS_1, current);
		// V, I, P and Q (documented, 0x2000..0x2021), apparent power (not in the
		// manual's Table 11), power factor and frequency are read as separate tasks.
		// Note: the Modbus bridge marks the whole meter defective when any task
		// fails, so every range read here must exist on the firmware. All ranges
		// were read live on firmware 132 (19 Dec 2026).
		// 0x2032..0x2043 are not documented; 0x2032..0x2037 are read raw below.
		final var modbusProtocol = new ModbusProtocol(this, //
				new FC4ReadInputRegistersTask(0x2000, Priority.HIGH, //
						m(lineVoltage(phaseRotation, L1), new FloatDoublewordElement(0x2000), SCALE_FACTOR_2), //
						m(lineVoltage(phaseRotation, L2), new FloatDoublewordElement(0x2002), SCALE_FACTOR_2), //
						m(lineVoltage(phaseRotation, L3), new FloatDoublewordElement(0x2004), SCALE_FACTOR_2), //
						m(phaseRotation.channelVoltageL1(), new FloatDoublewordElement(0x2006), SCALE_FACTOR_2), //
						m(phaseRotation.channelVoltageL2(), new FloatDoublewordElement(0x2008), SCALE_FACTOR_2), //
						m(phaseRotation.channelVoltageL3(), new FloatDoublewordElement(0x200A), SCALE_FACTOR_2), //
						m(phaseRotation.channelCurrentL1(), new FloatDoublewordElement(0x200C), current), //
						m(phaseRotation.channelCurrentL2(), new FloatDoublewordElement(0x200E), current), //
						m(phaseRotation.channelCurrentL3(), new FloatDoublewordElement(0x2010), current), //
						m(ElectricityMeter.ChannelId.ACTIVE_POWER, new FloatDoublewordElement(0x2012), power), //
						m(phaseRotation.channelActivePowerL1(), new FloatDoublewordElement(0x2014), power), //
						m(phaseRotation.channelActivePowerL2(), new FloatDoublewordElement(0x2016), power), //
						m(phaseRotation.channelActivePowerL3(), new FloatDoublewordElement(0x2018), power), //
						m(ElectricityMeter.ChannelId.REACTIVE_POWER, new FloatDoublewordElement(0x201A), power), //
						m(reactivePower(phaseRotation, L1), new FloatDoublewordElement(0x201C), power), //
						m(reactivePower(phaseRotation, L2), new FloatDoublewordElement(0x201E), power), //
						m(reactivePower(phaseRotation, L3), new FloatDoublewordElement(0x2020), power)), //
				new FC4ReadInputRegistersTask(0x2022, Priority.HIGH, //
						m(MeterChintDtsu666.ChannelId.APPARENT_POWER, new FloatDoublewordElement(0x2022), apparent), //
						m(apparentPower(phaseRotation, L1), new FloatDoublewordElement(0x2024), apparent), //
						m(apparentPower(phaseRotation, L2), new FloatDoublewordElement(0x2026), apparent), //
						m(apparentPower(phaseRotation, L3), new FloatDoublewordElement(0x2028), apparent)), //
				new FC4ReadInputRegistersTask(0x202A, Priority.HIGH, //
						m(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, new FloatDoublewordElement(0x202A),
								DIRECT_1_TO_1), //
						m(powerFactor(phaseRotation, L1), new FloatDoublewordElement(0x202C), DIRECT_1_TO_1), //
						m(powerFactor(phaseRotation, L2), new FloatDoublewordElement(0x202E), DIRECT_1_TO_1), //
						m(powerFactor(phaseRotation, L3), new FloatDoublewordElement(0x2030), DIRECT_1_TO_1)), //
				new FC4ReadInputRegistersTask(0x2044, Priority.HIGH, //
						m(ElectricityMeter.ChannelId.FREQUENCY, new FloatDoublewordElement(0x2044), SCALE_FACTOR_1)));

		// OpenEMS counts energy by power direction: ACTIVE_PRODUCTION_ENERGY is the
		// integral of positive ACTIVE_POWER and ACTIVE_CONSUMPTION_ENERGY of negative
		// (see ElectricityMeter). The meter reports import (ImpEp) as positive power,
		// so without invert ImpEp is production energy and ExpEp consumption energy.
		// The core Sum then books a GRID meter's import as grid buy, as it should.
		if (this.config.invert()) {
			modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
					m(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, new FloatDoublewordElement(0x4000), energy)));
			modbusProtocol.addTask(this.exportEnergyTask(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, energy));
		} else {
			modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
					m(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, new FloatDoublewordElement(0x4000), energy)));
			modbusProtocol.addTask(this.exportEnergyTask(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, energy));
		}
		// The registers the manual calls per-phase import energy (ImpEpA..C) and net
		// import (NetImpEp). On firmware 132 ImpEpA equals the total and ImpEpB/C stay
		// 0 under load, so they are read raw, as the meter sees them (not swapped by
		// invert), to keep history while CHINT explains them. Not used in any sum.
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x1020, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.REGISTER_1020_ENERGY, new FloatDoublewordElement(0x1020), energy), //
				m(MeterChintDtsu666.ChannelId.REGISTER_1022_ENERGY, new FloatDoublewordElement(0x1022), energy), //
				m(MeterChintDtsu666.ChannelId.REGISTER_1024_ENERGY, new FloatDoublewordElement(0x1024), energy), //
				m(MeterChintDtsu666.ChannelId.NET_IMPORT_ENERGY, new FloatDoublewordElement(0x1026), energy)));
		// Undocumented live values. 0x2032..0x2036 look per phase (about 23 on a
		// loaded meter, 66-78 on a nearly idle one; possibly current THD %). Read
		// raw, unscaled, for history only (LOW persistence).
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x2032, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.REGISTER_2032, new FloatDoublewordElement(0x2032)), //
				m(MeterChintDtsu666.ChannelId.REGISTER_2034, new FloatDoublewordElement(0x2034)), //
				m(MeterChintDtsu666.ChannelId.REGISTER_2036, new FloatDoublewordElement(0x2036))));
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x2046, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.REGISTER_2046, new FloatDoublewordElement(0x2046)), //
				m(MeterChintDtsu666.ChannelId.REGISTER_2048, new FloatDoublewordElement(0x2048))));
		// Reactive energy per quadrant, as the meter sees it (not swapped by invert).
		// Q1Eq is read with ExpEp; Q2Eq..Q4Eq in one read, skipping the registers
		// between them (not documented).
		modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x103C, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q2, new FloatDoublewordElement(0x103C), energy), //
				new DummyRegisterElement(0x103E, 0x1045), //
				m(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q3, new FloatDoublewordElement(0x1046), energy), //
				new DummyRegisterElement(0x1048, 0x104F), //
				m(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q4, new FloatDoublewordElement(0x1050), energy)));

		// Meter settings: 16-bit signed holding registers (FC3, as in the manual
		// and the live read). UrAt is the PT ratio x 10.
		modbusProtocol.addTask(new FC3ReadRegistersTask(0x0000, Priority.LOW, //
				m(MeterChintDtsu666.ChannelId.METER_FIRMWARE_VERSION, new SignedWordElement(0x0000)), //
				new DummyRegisterElement(0x0001, 0x0002), //
				m(MeterChintDtsu666.ChannelId.METER_WIRING_MODE, new SignedWordElement(0x0003)), //
				new DummyRegisterElement(0x0004, 0x0005), //
				m(MeterChintDtsu666.ChannelId.METER_CT_RATIO, new SignedWordElement(0x0006)), //
				m(MeterChintDtsu666.ChannelId.METER_PT_RATIO, new SignedWordElement(0x0007),
						new ElementToChannelConverter(value -> value == null ? null
								: ((Number) value).doubleValue() / 10)), //
				new DummyRegisterElement(0x0008, 0x002C), //
				m(MeterChintDtsu666.ChannelId.METER_BAUD_RATE_CODE, new SignedWordElement(0x002D)), //
				m(MeterChintDtsu666.ChannelId.METER_ADDRESS, new SignedWordElement(0x002E))));

		return modbusProtocol;
	}

	/**
	 * Reads ExpEp (0x1028), ExpEpA..C and NetExpEp (0x102A..0x1031, raw) and Q1Eq
	 * (0x1032) in one request.
	 *
	 * @param exportChannel the channel for the export energy
	 * @param energy        the kWh-to-Wh and CT-ratio converter
	 * @return the task
	 */
	private FC4ReadInputRegistersTask exportEnergyTask(ElectricityMeter.ChannelId exportChannel,
			ElementToChannelConverter energy) {
		return new FC4ReadInputRegistersTask(0x1028, Priority.LOW, //
				m(exportChannel, new FloatDoublewordElement(0x1028), energy), //
				m(MeterChintDtsu666.ChannelId.REGISTER_102A_ENERGY, new FloatDoublewordElement(0x102A), energy), //
				m(MeterChintDtsu666.ChannelId.REGISTER_102C_ENERGY, new FloatDoublewordElement(0x102C), energy), //
				m(MeterChintDtsu666.ChannelId.REGISTER_102E_ENERGY, new FloatDoublewordElement(0x102E), energy), //
				m(MeterChintDtsu666.ChannelId.NET_EXPORT_ENERGY, new FloatDoublewordElement(0x1030), energy), //
				m(MeterChintDtsu666.ChannelId.REACTIVE_ENERGY_Q1, new FloatDoublewordElement(0x1032), energy));
	}

	/**
	 * Picks the channel of the source phase that a meter phase is wired to.
	 *
	 * @param rotation   the {@link PhaseRotation}
	 * @param meterPhase the phase as seen by the meter
	 * @param l1         the channel for source phase L1
	 * @param l2         the channel for source phase L2
	 * @param l3         the channel for source phase L3
	 * @return the channel after applying the phase rotation
	 */
	private static io.openems.edge.common.channel.ChannelId rotate(PhaseRotation rotation, SinglePhase meterPhase,
			io.openems.edge.common.channel.ChannelId l1, io.openems.edge.common.channel.ChannelId l2,
			io.openems.edge.common.channel.ChannelId l3) {
		return switch (rotation.get(meterPhase)) {
		case L1 -> l1;
		case L2 -> l2;
		case L3 -> l3;
		};
	}

	private static io.openems.edge.common.channel.ChannelId reactivePower(PhaseRotation rotation,
			SinglePhase meterPhase) {
		return rotate(rotation, meterPhase, ElectricityMeter.ChannelId.REACTIVE_POWER_L1,
				ElectricityMeter.ChannelId.REACTIVE_POWER_L2, ElectricityMeter.ChannelId.REACTIVE_POWER_L3);
	}

	private static io.openems.edge.common.channel.ChannelId apparentPower(PhaseRotation rotation,
			SinglePhase meterPhase) {
		return rotate(rotation, meterPhase, MeterChintDtsu666.ChannelId.APPARENT_POWER_L1,
				MeterChintDtsu666.ChannelId.APPARENT_POWER_L2, MeterChintDtsu666.ChannelId.APPARENT_POWER_L3);
	}

	private static io.openems.edge.common.channel.ChannelId powerFactor(PhaseRotation rotation,
			SinglePhase meterPhase) {
		return rotate(rotation, meterPhase, MeterChintDtsu666.ChannelId.POWER_FACTOR_L1,
				MeterChintDtsu666.ChannelId.POWER_FACTOR_L2, MeterChintDtsu666.ChannelId.POWER_FACTOR_L3);
	}

	/**
	 * Line-to-line voltage that starts at the given meter phase: L1 is Uab, L2 is
	 * Ubc, L3 is Uca. Relies on every {@link PhaseRotation} being cyclic, so the
	 * rotated pair is again a forward pair (L1-L2, L2-L3 or L3-L1).
	 *
	 * @param rotation   the {@link PhaseRotation}
	 * @param meterPhase the first phase of the pair, as seen by the meter
	 * @return the channel after applying the phase rotation
	 */
	private static io.openems.edge.common.channel.ChannelId lineVoltage(PhaseRotation rotation,
			SinglePhase meterPhase) {
		return rotate(rotation, meterPhase, MeterChintDtsu666.ChannelId.VOLTAGE_L1_L2,
				MeterChintDtsu666.ChannelId.VOLTAGE_L2_L3, MeterChintDtsu666.ChannelId.VOLTAGE_L3_L1);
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
