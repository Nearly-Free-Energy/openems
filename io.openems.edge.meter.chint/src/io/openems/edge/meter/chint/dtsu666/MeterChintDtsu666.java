package io.openems.edge.meter.chint.dtsu666;

import io.openems.common.channel.AccessMode;
import io.openems.common.channel.Unit;
import io.openems.common.types.OpenemsType;
import io.openems.edge.common.channel.Doc;
import io.openems.edge.common.channel.DoubleReadChannel;
import io.openems.edge.common.channel.IntegerReadChannel;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.modbusslave.ModbusSlave;
import io.openems.edge.common.modbusslave.ModbusSlaveNatureTable;
import io.openems.edge.meter.api.ElectricityMeter;

public interface MeterChintDtsu666 extends ElectricityMeter, OpenemsComponent, ModbusSlave {

	public enum ChannelId implements io.openems.edge.common.channel.ChannelId {
		TOTAL_POWER_FACTOR(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE)), //
		/**
		 * Power factor L1 (registers 0x202C-0x2030, after phase rotation), scale 1000
		 * = 1.000. Not scaled by the CT/PT ratio.
		 */
		POWER_FACTOR_L1(Doc.of(OpenemsType.INTEGER) //
				.unit(Unit.NONE)), //
		POWER_FACTOR_L2(Doc.of(OpenemsType.INTEGER) //
				.unit(Unit.NONE)), //
		POWER_FACTOR_L3(Doc.of(OpenemsType.INTEGER) //
				.unit(Unit.NONE)), //

		/**
		 * Raw value of holding register 0x0006 (IrAt): current transformer ratio,
		 * 1-9999.
		 */
		IR_AT(Doc.of(OpenemsType.INTEGER) //
				.text("Raw CT ratio register IrAt (0x0006)")), //
		/**
		 * Raw value of holding register 0x0007 (UrAt): voltage transformer ratio in
		 * steps of 0.1 (10 = 1.0).
		 */
		UR_AT(Doc.of(OpenemsType.INTEGER) //
				.text("Raw PT ratio register UrAt (0x0007), value x 0.1")), //
		/**
		 * Effective CT ratio applied to current and power. From the configuration
		 * (ratio source CONFIG) or from IrAt (ratio source METER): empty until IrAt
		 * has been read once, a later failed or out-of-range read keeps the last good
		 * value, 0 means 1.
		 */
		CT_RATIO(Doc.of(OpenemsType.INTEGER) //
				.text("Effective CT ratio applied to current and power (1 = direct connection)")), //
		/**
		 * Effective PT ratio applied to voltage and power; same rules as
		 * {@link #CT_RATIO}, based on UrAt.
		 */
		PT_RATIO(Doc.of(OpenemsType.DOUBLE) //
				.text("Effective PT ratio applied to voltage and power (1.0 = direct connection)")), //

		// Secondary-side values from the 0x2000 measurement block, before CT/PT
		// scaling and kept as decimals so scaling happens before rounding. Indexed by
		// meter terminal, i.e. before phase rotation. Only used when a ratio other
		// than 1 can apply (ratio source METER, or CONFIG with a ratio other than 1).
		METER_VOLTAGE_L1(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIVOLT)), //
		METER_VOLTAGE_L2(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIVOLT)), //
		METER_VOLTAGE_L3(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIVOLT)), //
		METER_CURRENT_L1(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIAMPERE)), //
		METER_CURRENT_L2(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIAMPERE)), //
		METER_CURRENT_L3(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.MILLIAMPERE)), //
		// Active power: the "invert" setting is ALREADY applied to these values (in
		// the Modbus converter); only the CT/PT ratio is not.
		METER_ACTIVE_POWER(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.WATT)), //
		METER_ACTIVE_POWER_L1(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.WATT)), //
		METER_ACTIVE_POWER_L2(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.WATT)), //
		METER_ACTIVE_POWER_L3(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.WATT)), //
		// Reactive power (0x201A-0x2020): like active power, "invert" is ALREADY
		// applied; the CT/PT ratio is not.
		METER_REACTIVE_POWER(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.VOLT_AMPERE_REACTIVE)), //
		METER_REACTIVE_POWER_L1(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.VOLT_AMPERE_REACTIVE)), //
		METER_REACTIVE_POWER_L2(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.VOLT_AMPERE_REACTIVE)), //
		METER_REACTIVE_POWER_L3(Doc.of(OpenemsType.DOUBLE) //
				.unit(Unit.VOLT_AMPERE_REACTIVE)), //
		/**
		 * Total import energy as read from 0x4000, unscaled. Published to the
		 * standard energy channel only while CT x PT = 1 (microgrid-gateway#136).
		 */
		METER_ACTIVE_ENERGY(Doc.of(OpenemsType.LONG) //
				.unit(Unit.CUMULATED_WATT_HOURS)), //
		/**
		 * Total export (reverse) energy as read from 0x1028 (ExpEp), unscaled.
		 * Published to the standard energy channel only while CT x PT = 1, like
		 * {@link #METER_ACTIVE_ENERGY} (microgrid-gateway#136).
		 */
		METER_ACTIVE_EXPORT_ENERGY(Doc.of(OpenemsType.LONG) //
				.unit(Unit.CUMULATED_WATT_HOURS)), //
		;

		private final Doc doc;

		private ChannelId(Doc doc) {
			this.doc = doc;
		}

		@Override
		public Doc doc() {
			return this.doc;
		}
	}

	/**
	 * Gets the Channel for {@link ChannelId#IR_AT}.
	 *
	 * @return the Channel
	 */
	public default IntegerReadChannel getIrAtChannel() {
		return this.channel(ChannelId.IR_AT);
	}

	/**
	 * Gets the Channel for {@link ChannelId#UR_AT}.
	 *
	 * @return the Channel
	 */
	public default IntegerReadChannel getUrAtChannel() {
		return this.channel(ChannelId.UR_AT);
	}

	/**
	 * Gets the Channel for {@link ChannelId#CT_RATIO}.
	 *
	 * @return the Channel
	 */
	public default IntegerReadChannel getCtRatioChannel() {
		return this.channel(ChannelId.CT_RATIO);
	}

	/**
	 * Internal method to set the 'nextValue' on {@link ChannelId#CT_RATIO} Channel.
	 *
	 * @param value the next value
	 */
	public default void _setCtRatio(Integer value) {
		this.getCtRatioChannel().setNextValue(value);
	}

	/**
	 * Gets the Channel for {@link ChannelId#PT_RATIO}.
	 *
	 * @return the Channel
	 */
	public default DoubleReadChannel getPtRatioChannel() {
		return this.channel(ChannelId.PT_RATIO);
	}

	/**
	 * Internal method to set the 'nextValue' on {@link ChannelId#PT_RATIO} Channel.
	 *
	 * @param value the next value
	 */
	public default void _setPtRatio(Double value) {
		this.getPtRatioChannel().setNextValue(value);
	}

	/**
	 * Provides a Modbus table for the DTSU666-specific channels.
	 *
	 * @param accessMode filters the Modbus records that should be shown
	 * @return the {@link ModbusSlaveNatureTable}
	 */
	public static ModbusSlaveNatureTable getModbusSlaveNatureTable(AccessMode accessMode) {
		return ModbusSlaveNatureTable.of(MeterChintDtsu666.class, accessMode, 100) //
				.build();
	}
}
