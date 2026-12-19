package io.openems.edge.meter.chint.dtsu666;

import io.openems.common.channel.AccessMode;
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
				.unit(Unit.NONE)), //
		POWER_FACTOR_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE)), //
		POWER_FACTOR_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE)), //
		POWER_FACTOR_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.NONE)), //
		// Apparent power, primary side (multiplied by ctRatio), never inverted.
		APPARENT_POWER(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE)), //
		APPARENT_POWER_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE)), //
		APPARENT_POWER_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE)), //
		APPARENT_POWER_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.VOLT_AMPERE)), //
		// Line-to-line voltages.
		VOLTAGE_L1_L2(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT)), //
		VOLTAGE_L2_L3(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT)), //
		VOLTAGE_L3_L1(Doc.of(OpenemsType.INTEGER)//
				.unit(Unit.MILLIVOLT)), //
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
