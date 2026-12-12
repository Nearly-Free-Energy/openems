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
import java.util.Optional;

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
import io.openems.edge.bridge.modbus.api.ModbusComponent;
import io.openems.edge.bridge.modbus.api.ModbusProtocol;
import io.openems.edge.bridge.modbus.api.element.FloatDoublewordElement;
import io.openems.edge.bridge.modbus.api.element.UnsignedWordElement;
import io.openems.edge.bridge.modbus.api.task.FC3ReadRegistersTask;
import io.openems.edge.bridge.modbus.api.task.FC4ReadInputRegistersTask;
import io.openems.edge.common.channel.IntegerReadChannel;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.modbusslave.ModbusSlave;
import io.openems.edge.common.modbusslave.ModbusSlaveNatureTable;
import io.openems.edge.common.modbusslave.ModbusSlaveTable;
import io.openems.edge.common.taskmanager.Priority;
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

	private static final int CT_RATIO_FALLBACK = 1;
	private static final double PT_RATIO_FALLBACK = 1.0;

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

	@Override
	protected ModbusProtocol defineModbusProtocol() {
		final var phaseRotation = this.getPhaseRotation();
		final var invert = this.config.invert();
		final var modbusProtocol = new ModbusProtocol(this, //
				// CT ratio (IrAt) and PT ratio (UrAt, x 0.1) holding registers, FC3 per the
				// Chint DTSU666 user manual, Table 11.
				new FC3ReadRegistersTask(0x0006, Priority.LOW, //
						m(MeterChintDtsu666.ChannelId.IR_AT, new UnsignedWordElement(0x0006)), //
						m(MeterChintDtsu666.ChannelId.UR_AT, new UnsignedWordElement(0x0007))), //
				// The 0x2000 measurement block holds SECONDARY-side values; they are read
				// into METER_* channels and scaled by CT/PT ratio in applyRatios().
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
								SCALE_FACTOR_MINUS_1_AND_INVERT_IF_TRUE(invert))), //
				new FC4ReadInputRegistersTask(0x202A, Priority.HIGH, //
						m(MeterChintDtsu666.ChannelId.TOTAL_POWER_FACTOR, new FloatDoublewordElement(0x202A),
								DIRECT_1_TO_1)), //
				new FC4ReadInputRegistersTask(0x2044, Priority.HIGH, //
						m(ElectricityMeter.ChannelId.FREQUENCY, new FloatDoublewordElement(0x2044), SCALE_FACTOR_1)));

		// TODO(microgrid-gateway#136): energy at 0x4000 is published UNSCALED. It is
		// not yet known whether this register holds primary- or secondary-side
		// energy; the bench test in microgrid-gateway#136 settles it. If secondary,
		// multiply by CT_RATIO x PT_RATIO like active power.
		if (invert) {
			modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
					m(ElectricityMeter.ChannelId.ACTIVE_PRODUCTION_ENERGY, new FloatDoublewordElement(0x4000),
							SCALE_FACTOR_3)));
		} else {
			modbusProtocol.addTask(new FC4ReadInputRegistersTask(0x4000, Priority.LOW, //
					m(ElectricityMeter.ChannelId.ACTIVE_CONSUMPTION_ENERGY, new FloatDoublewordElement(0x4000),
							SCALE_FACTOR_3)));
		}

		this.setUpdatedChannels(phaseRotation);

		return modbusProtocol;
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
	 * Registers the listeners that keep CT/PT ratio and the scaled
	 * {@link ElectricityMeter} channels up to date. Mirrors the KDK 2PUCT pattern
	 * ({@code MeterKdk2puctImpl.setUpdatedCurrentAndPowerChannels()}).
	 *
	 * @param phaseRotation the configured {@link PhaseRotation}
	 */
	private void setUpdatedChannels(PhaseRotation phaseRotation) {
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
						phaseRotation.channelActivePowerL3(), Scaling.POWER));

		// Start with ratio 1 so values are published even before IrAt/UrAt are read.
		this.updateRatios();

		this.getIrAtChannel().onSetNextValue(value -> {
			this.updateRatios();
			this.applyAllRatios();
		});
		this.getUrAtChannel().onSetNextValue(value -> {
			this.updateRatios();
			this.applyAllRatios();
		});

		for (var scaledChannel : this.scaledChannels) {
			IntegerReadChannel source = this.channel(scaledChannel.source());
			source.onSetNextValue(value -> this.applyRatio(scaledChannel));
		}
	}

	/**
	 * Updates CT_RATIO and PT_RATIO from the raw IrAt/UrAt registers. A missing,
	 * failed or zero register falls back to 1, so direct-connect meters read
	 * exactly as without scaling.
	 */
	private void updateRatios() {
		this._setCtRatio(toCtRatio(this.getIrAtChannel().getNextValue().get()));
		this._setPtRatio(toPtRatio(this.getUrAtChannel().getNextValue().get()));
	}

	/**
	 * Converts a raw IrAt register value to the effective CT ratio.
	 *
	 * @param irAt the raw IrAt value, may be null
	 * @return the CT ratio; 1 if irAt is null or not positive
	 */
	protected static int toCtRatio(Integer irAt) {
		if (irAt == null || irAt <= 0) {
			return CT_RATIO_FALLBACK;
		}
		return irAt;
	}

	/**
	 * Converts a raw UrAt register value (x 0.1) to the effective PT ratio.
	 *
	 * @param urAt the raw UrAt value, may be null
	 * @return the PT ratio; 1.0 if urAt is null or not positive
	 */
	protected static double toPtRatio(Integer urAt) {
		if (urAt == null || urAt <= 0) {
			return PT_RATIO_FALLBACK;
		}
		return urAt / 10.0;
	}

	private void applyAllRatios() {
		for (var scaledChannel : this.scaledChannels) {
			this.applyRatio(scaledChannel);
		}
	}

	/**
	 * Calculates the primary-side value of one channel and sets it on the
	 * {@link ElectricityMeter} target channel.
	 *
	 * @param scaledChannel the source/target mapping
	 */
	private void applyRatio(ScaledChannel scaledChannel) {
		IntegerReadChannel source = this.channel(scaledChannel.source());
		var value = source.getNextValue().get();
		Integer result = null;
		if (value != null) {
			var ct = Optional.ofNullable(this.getCtRatioChannel().getNextValue().get()).orElse(CT_RATIO_FALLBACK);
			var pt = Optional.ofNullable(this.getPtRatioChannel().getNextValue().get()).orElse(PT_RATIO_FALLBACK);
			var factor = switch (scaledChannel.scaling()) {
			case VOLTAGE -> pt;
			case CURRENT -> (double) ct;
			case POWER -> ct * pt;
			};
			result = toInt(value * factor);
		}
		this.channel(scaledChannel.target()).setNextValue(result);
	}

	private static int toInt(double value) {
		var rounded = Math.round(value);
		if (rounded > Integer.MAX_VALUE) {
			return Integer.MAX_VALUE;
		}
		if (rounded < Integer.MIN_VALUE) {
			return Integer.MIN_VALUE;
		}
		return (int) rounded;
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
