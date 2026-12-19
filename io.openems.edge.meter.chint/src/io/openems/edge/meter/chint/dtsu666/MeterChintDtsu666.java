package io.openems.edge.meter.chint.dtsu666;

import io.openems.common.channel.AccessMode;
import io.openems.common.channel.Level;
import io.openems.common.channel.PersistencePriority;
import io.openems.common.channel.Unit;
import io.openems.common.types.OpenemsType;
import io.openems.edge.common.channel.Doc;
import io.openems.edge.common.component.OpenemsComponent;
import io.openems.edge.common.modbusslave.ModbusSlave;
import io.openems.edge.common.modbusslave.ModbusSlaveNatureTable;
import io.openems.edge.meter.api.ElectricityMeter;

public interface MeterChintDtsu666 extends ElectricityMeter, OpenemsComponent, ModbusSlave {

	public enum ChannelId implements io.openems.edge.common.channel.ChannelId {
		// Power factors: 1000 = 1.000, not scaled by ctRatio, not inverted.
		TOTAL_POWER_FACTOR(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		POWER_FACTOR_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Apparent power, primary side (multiplied by ctRatio), never inverted.
		APPARENT_POWER(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		APPARENT_POWER_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Line-to-line voltages.
		VOLTAGE_L1_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		VOLTAGE_L2_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		VOLTAGE_L3_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Reactive energy per quadrant (Q1Eq..Q4Eq), primary side, not swapped by
		// invert.
		REACTIVE_ENERGY_Q1(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q2(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q3(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		REACTIVE_ENERGY_Q4(Doc.of(OpenemsType.LONG)//
				.unit(Unit.VOLT_AMPERE_REACTIVE_HOURS) //
				.persistencePriority(PersistencePriority.HIGH)), //
		// Meter settings (keyboard parameters 0x0000..0x0007).
		METER_FIRMWARE_VERSION(Doc.of(OpenemsType.INTEGER)//
				.persistencePriority(PersistencePriority.LOW)), //
		METER_WIRING_MODE(Doc.of(OpenemsType.INTEGER)//
				.text("0: three phase four wire, 1: three phase three wire") //
				.persistencePriority(PersistencePriority.LOW)), //
		METER_CT_RATIO(Doc.of(OpenemsType.INTEGER)//
				.persistencePriority(PersistencePriority.LOW)), //
		METER_PT_RATIO(Doc.of(OpenemsType.DOUBLE)//
				.persistencePriority(PersistencePriority.LOW)), //
		CT_RATIO_MISMATCH(Doc.of(Level.WARNING)//
				.text("CT ratio on the meter (IrAt) differs from the configured ctRatio")), //
		WIRING_MODE_NOT_FOUR_WIRE(Doc.of(Level.WARNING)//
				.text("Meter is set to three phase three wire (net = 1); this driver expects three phase four wire")), //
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
