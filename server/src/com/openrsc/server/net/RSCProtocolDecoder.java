package com.openrsc.server.net;

import com.openrsc.server.net.rsc.ISAACContainer;
import com.openrsc.server.net.rsc.ReverseOpcodeLookup;
import com.openrsc.server.net.rsc.enums.OpcodeIn;
import com.openrsc.server.net.rsc.parsers.impl.Payload196Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload198Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload199Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload201Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload202Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload203Parser;
import com.openrsc.server.net.rsc.parsers.impl.Payload235Parser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.CorruptedFrameException;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import io.netty.util.AttributeMap;

import java.util.List;

public final class RSCProtocolDecoder extends ByteToMessageDecoder implements AttributeMap {
	public static final AttributeKey<ConnectionAttachment> attachment = AttributeKey.valueOf("conn-attachment");
	private static final int MAX_UNDECIDED_CUSTOM_FRAME_LENGTH = 8192;
	private static final int MAX_CUSTOM_LOGIN_STRING_LENGTH = 20;
	private static final int MAX_CUSTOM_EMAIL_LENGTH = 254;
	private static final int MAX_CUSTOM_CLIENT_VERSION = 1_000_000;

	/** The frame validator and login reader must agree on the encryption header. */
	public static boolean usesLegacyCustomLogin(int clientVersion) {
		return clientVersion < 10010;
	}

	@Override
	protected void decode(ChannelHandlerContext ctx, ByteBuf buffer, List<Object> out) throws Exception {
		final Channel channel = ctx.channel();
		ConnectionAttachment att = channel.attr(attachment).get();

		if (att != null && att.authenticClient != null) {
			Short authenticClient = att.authenticClient.get();

			if (authenticClient == null) {
				// Not known yet if connection is to authentic client or not yet.
				// We can find out pretty quickly if it's inauthentic, because the inauthentic Open RSC Client should ask for server configs immediately.
				if (decodeUndecidedCustomFrame(buffer, out, att)) {
					return;
				}
				if (buffer.readableBytes() > 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedByte();
					int lengthLength;
					if (length >= 160) {
						length = 256 * length - (40960 - buffer.readUnsignedByte());
						lengthLength = 2;
					} else {
						lengthLength = 1;
					}

					if (buffer.readableBytes() >= length && length > 0) {
						int opcode;

						if (att != null && att.ISAAC != null) {
							ISAACContainer isaacContainer = att.ISAAC.get();
							if (isaacContainer != null) {
								if (lengthLength == 1) {
									ByteBuf bufferOrdered = Unpooled.buffer(length);
									byte lastByte = buffer.readByte();
									buffer.readBytes(bufferOrdered, length - 1);
									bufferOrdered.writeByte(lastByte);

									int encodedOpcode = bufferOrdered.readByte() & 0xFF;

									opcode = (isaacContainer.decodeOpcode(encodedOpcode) & 0xFF);

									Packet packet = new Packet(opcode, bufferOrdered);
									addPacketToIncoming(out, att, packet);
									return;

								} else {
									int encodedOpcode = buffer.readByte() & 0xFF;
									opcode = (isaacContainer.decodeOpcode(encodedOpcode) & 0xFF);
								}
							} else {
								if (lengthLength == 1) {
									ByteBuf bufferOrdered = Unpooled.buffer(length);
									byte lastByte = buffer.readByte();
									buffer.readBytes(bufferOrdered, length - 1);
									bufferOrdered.writeByte(lastByte);

									opcode = bufferOrdered.readByte() & 0xFF;

									Packet packet = new Packet(opcode, bufferOrdered);
									// Packet.printPacket(packet, "Incoming");
									addPacketToIncoming(out, att, packet);
									return;
								} else {
									opcode = (buffer.readByte()) & 0xFF;

								}
							}
						} else {
							opcode = (buffer.readByte()) & 0xFF;
						}
						length -= 1;

						ByteBuf data = Unpooled.buffer(length);
						buffer.readBytes(data, length);
						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
						// Packet.printPacket(packet, "Incoming");

					} else {
						if (buffer.readableBytes() > 0) {
							byte bLength = buffer.readByte();
							if (bLength == 1 && buffer.readableBytes() > 0) {
								att.authenticClient.set((short)-1);
								byte theOnlyByte = buffer.readByte();
								if (theOnlyByte == (byte) 19) {
									Packet packet = new Packet(19, Unpooled.buffer(1));
									addPacketToIncoming(out, att, packet);
								} else {
									buffer.resetReaderIndex();
								}
							} else {
								// likely inauthentic Login packet
								buffer.resetReaderIndex();

								int loginLength = buffer.readUnsignedShort();
								if (buffer.readableBytes() >= loginLength && loginLength > 0) {
									int opcode = (buffer.readByte()) & 0xFF;
									if (buffer.readableBytes() >= 38
										&& (ReverseOpcodeLookup.getOpcode(opcode) == OpcodeIn.LOGIN)) {
										att.authenticClient.set((short)-1);
									}
									else if (buffer.readableBytes() < 80
										&& ReverseOpcodeLookup.getOpcode(opcode) == OpcodeIn.REGISTER_ACCOUNT) {
										att.authenticClient.set((short)-1);
									} else if (opcode > 2 && ReverseOpcodeLookup.getOpcode(opcode) != OpcodeIn.RELOGIN) {
										att.authenticClient.set((short)-1);
									}
									loginLength -= 1;
									ByteBuf data = Unpooled.buffer(loginLength);
									buffer.readBytes(data, loginLength);
									Packet packet = new Packet(opcode, data);
									// Packet.printPacket(packet, "Incoming");
									addPacketToIncoming(out, att, packet);
								} else {
									buffer.resetReaderIndex();
								}
							}
						} else {
							buffer.resetReaderIndex();
						}
					}
				}
			} else if (authenticClient >= 183) {
				// RSC Client with ISAAC
				if (buffer.readableBytes() >= 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedByte();
					int lengthLength;
					if (length >= 160) {
						length = 256 * length - (40960 - buffer.readUnsignedByte());
						lengthLength = 2;
					} else {
						lengthLength = 1;
					}

					if (buffer.readableBytes() >= length && length > 0) {
						int opcode;

						if (att != null && att.ISAAC != null) {
							ISAACContainer isaacContainer = att.ISAAC.get();
							if (isaacContainer != null) {
								if (lengthLength == 1) {
									ByteBuf bufferOrdered = Unpooled.buffer(length);
									byte lastByte = buffer.readByte();
									buffer.readBytes(bufferOrdered, length - 1);
									bufferOrdered.writeByte(lastByte);

									int encodedOpcode = bufferOrdered.readByte() & 0xFF;

									// TODO: it would be very nice if mitigation for when the client opcode is received improperly were not needed.
									// Ideally, it should just always sync all by itself without opcodeTries & its loop.
									// Possibly something is wrong with the way the server starts accepting data, it may open that channel too late or be busy.
									//
									// There is a benefit to keeping this mitigation code too though. If the user's internet disappears for a moment
									// then ISAAC would be unavoidably desynced. This code will resync in that case as well.
									int opcodeTries = 0;
									while (opcodeTries < 256) { // after 256 tries, it would have looped all the way around. Unlikely to happen, but need a place to stop.
										opcode = (isaacContainer.decodeOpcode(encodedOpcode) & 0xFF);
										opcodeTries++;

										// A check on whether or not the opcode's length is known invalid should be considered a good thing & retained,
										// even if this problem of getting good ISAAC sync on login is fixed.

										boolean isPossiblyValid;
										if (authenticClient > 204) {
											isPossiblyValid = Payload235Parser.isPossiblyValid(opcode, length, 235)
												|| Payload235Parser.isPossiblyValid(opcode, length, 175);
										} else if (authenticClient > 202) {
											isPossiblyValid = Payload203Parser.isPossiblyValid(opcode, length);
										} else if (authenticClient > 201) {
											isPossiblyValid = Payload202Parser.isPossiblyValid(opcode, length);
										} else if (authenticClient > 199) {
											isPossiblyValid = Payload201Parser.isPossiblyValid(opcode, length);
										} else if (authenticClient > 198) {
											isPossiblyValid = Payload199Parser.isPossiblyValid(opcode, length);
										} else if (authenticClient > 196) {
											isPossiblyValid = Payload198Parser.isPossiblyValid(opcode, length);
										} else {
											isPossiblyValid = Payload196Parser.isPossiblyValid(opcode, length);
										}
										if (isPossiblyValid) {
											Packet packet = new Packet(opcode, bufferOrdered);
											addPacketToIncoming(out, att, packet);
											return;
										} else {
											System.out.println(String.format("Caught invalid incoming opcode;; enc: %d; dec: %d; len: %d; isPossiblyValid: %b; opcodeTries: %d", encodedOpcode, opcode, length, isPossiblyValid, opcodeTries));
										}
									}
									// return without writing out any packet.
									return;

								} else {
									int encodedOpcode = buffer.readByte() & 0xFF;
									opcode = (isaacContainer.decodeOpcode(encodedOpcode) & 0xFF);
								}
							} else {
								opcode = (buffer.readByte()) & 0xFF;
							}
						} else {
							opcode = (buffer.readByte()) & 0xFF;
						}
						length -= 1;

						ByteBuf data = Unpooled.buffer(length);
						buffer.readBytes(data, length);
						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
						// Packet.printPacket(packet, "Incoming");


					} else {
						buffer.resetReaderIndex();
					}
				}
			} else if (authenticClient >= 175) {
				// TODO: implement the actual non-isaac opcode encryption scheme, for now ignored
				if (buffer.readableBytes() >= 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedByte();
					int lengthLength;
					if (length >= 160) {
						length = 256 * length - (40960 - buffer.readUnsignedByte());
						lengthLength = 2;
					} else {
						lengthLength = 1;
					}

					if (buffer.readableBytes() >= length && length > 0) {
						ByteBuf data;
						if (lengthLength == 1) {
							data = Unpooled.buffer(length);
							byte lastByte = buffer.readByte();
							buffer.readBytes(data, length - 1);
							data.writeByte(lastByte);
						} else {
							data = Unpooled.buffer(length);
							buffer.readBytes(data, length);
							length -= 1;
						}
						int opcode = (data.readByte()) & 0xFF;

						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
						// Packet.printPacket(packet, "Incoming");
					} else {
						buffer.resetReaderIndex();
					}
				}

			} else if (authenticClient >= 93) {
				if (buffer.readableBytes() >= 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedByte();
					int lengthLength;
					if (length >= 160) {
						length = 256 * length - (40960 - buffer.readUnsignedByte());
						lengthLength = 2;
					} else {
						lengthLength = 1;
					}

					if (buffer.readableBytes() >= length && length > 0) {
						ByteBuf data;
						if (lengthLength == 1) {
							data = Unpooled.buffer(length);
							byte lastByte = buffer.readByte();
							buffer.readBytes(data, length - 1);
							data.writeByte(lastByte);
						} else {
							data = Unpooled.buffer(length);
							buffer.readBytes(data, length);
							length -= 1;
						}
						int opcode = (data.readByte()) & 0xFF;

						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
						// Packet.printPacket(packet, "Incoming");
					} else {
						buffer.resetReaderIndex();
					}
				}
			} else if (authenticClient >= 14) {
				// set to 14 since its most likely, if ever a original RSC protocol could be reconstructed
				// currently though only goes to lines of May 2001 mudclient
				//TODO: verify works
				if (buffer.readableBytes() >= 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedShort();
					if (buffer.readableBytes() >= length && length > 0) {
						int opcode = (buffer.readByte()) & 0xFF;
						length -= 1;
						ByteBuf data = Unpooled.buffer(length);
						buffer.readBytes(data, length);
						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
					} else {
						buffer.resetReaderIndex();
					}
				}
			} else if (authenticClient == -1) {
				// not an authentic RSC Client
				if (buffer.readableBytes() > 2) {
					buffer.markReaderIndex();
					int length = buffer.readUnsignedShort();
					if (buffer.readableBytes() >= length && length > 0) {
						int opcode = (buffer.readByte()) & 0xFF;
						length -= 1;
						ByteBuf data = Unpooled.buffer(length);
						buffer.readBytes(data, length);
						Packet packet = new Packet(opcode, data);
						addPacketToIncoming(out, att, packet);
					} else {
						buffer.resetReaderIndex();
					}
				}
			}
		}
	}

	/**
	 * Handles two-byte custom-client framing before the connection has selected
	 * a protocol family. Returning true means either a complete custom frame was
	 * delivered or a plausible custom frame is still waiting for more bytes.
	 */
	private boolean decodeUndecidedCustomFrame(
		ByteBuf buffer, List<Object> out, ConnectionAttachment att)
		throws CorruptedFrameException {
		if (buffer.readableBytes() < 3) {
			return false;
		}

		final int frameStart = buffer.readerIndex();
		final int length = buffer.getUnsignedShort(frameStart);
		int opcode = buffer.getUnsignedByte(frameStart + 2);
		if (length == 0) {
			throw new CorruptedFrameException("Undecided custom-client frame has zero length");
		}

		final boolean initialConfig = length == 1 && opcode == 19;
		final boolean login = opcode == 0 || opcode == 19;
		final boolean registration = opcode == 2;
		final boolean recovery = opcode == RSCConnectionHandler.DISCORD_RECOVERY_OPCODE && length >= 8 && length <= 18;
		if (!initialConfig && !login && !registration && !recovery) {
			return false;
		}
		if (length > MAX_UNDECIDED_CUSTOM_FRAME_LENGTH) {
			throw new CorruptedFrameException(
				"Undecided custom-client frame exceeds "
					+ MAX_UNDECIDED_CUSTOM_FRAME_LENGTH + " bytes: " + length);
		}

		final int available = buffer.readableBytes();
		if (recovery && available >= 7
			&& buffer.getInt(frameStart + 3) != RSCConnectionHandler.DISCORD_RECOVERY_MAGIC) {
			return false;
		}
		if (!initialConfig && login && available >= 8
			&& !hasCustomLoginPrefix(buffer, frameStart, opcode)) {
			return false;
		}
		if (!initialConfig && registration && available >= 4
			&& !hasCustomRegistrationPrefix(buffer, frameStart, length, available)) {
			return false;
		}
		if (available < length + 2) {
			return true;
		}

		if (!initialConfig) {
			final int frameEnd = frameStart + length + 2;
			boolean structurallyValid;
			if (recovery) {
				structurallyValid = findPrintableLineEnd(buffer, frameStart + 7, frameEnd, 12) == frameEnd;
			} else {
				structurallyValid = login
					? isStructurallyValidCustomLogin(buffer, frameStart, length, opcode)
					: isStructurallyValidCustomRegistration(buffer, frameStart, length);
			}
			if (!structurallyValid) {
				throw new CorruptedFrameException("Malformed custom-client account frame");
			}
		}

		buffer.skipBytes(2);
		opcode = buffer.readUnsignedByte();
		final ByteBuf data = Unpooled.buffer(length - 1);
		buffer.readBytes(data, length - 1);
		att.authenticClient.set((short)-1);
		addPacketToIncoming(out, att, new Packet(opcode, data));
		return true;
	}

	private boolean hasCustomLoginPrefix(ByteBuf buffer, int frameStart, int opcode) {
		final int reconnecting = buffer.getUnsignedByte(frameStart + 3);
		final int clientVersion = buffer.getInt(frameStart + 4);
		return (reconnecting == 0 || reconnecting == 1)
			&& (opcode != 19 || reconnecting == 1)
			&& clientVersion > 0 && clientVersion <= MAX_CUSTOM_CLIENT_VERSION;
	}

	private boolean hasCustomRegistrationPrefix(
		ByteBuf buffer, int frameStart, int length, int available) {
		final int frameEnd = frameStart + Math.min(length + 2, available);
		final int start = frameStart + 3;
		final int limit = Math.min(frameEnd, start + MAX_CUSTOM_LOGIN_STRING_LENGTH + 1);
		for (int cursor = start; cursor < limit; cursor++) {
			final int value = buffer.getUnsignedByte(cursor);
			if (value == 10) {
				return true;
			}
			if (value < 32 || value > 126) {
				return false;
			}
		}
		return frameEnd < start + MAX_CUSTOM_LOGIN_STRING_LENGTH + 1;
	}

	private boolean isStructurallyValidCustomLogin(
		ByteBuf buffer, int frameStart, int length, int opcode) {
		if (length < 18 || !hasCustomLoginPrefix(buffer, frameStart, opcode)) {
			return false;
		}
		final int frameEnd = frameStart + length + 2;
		final int clientVersion = buffer.getInt(frameStart + 4);
		int cursor = findPrintableLineEnd(
			buffer, frameStart + 8, frameEnd, MAX_CUSTOM_LOGIN_STRING_LENGTH);
		if (cursor < 0) {
			return false;
		}

		if (RSCProtocolDecoder.usesLegacyCustomLogin(clientVersion)) {
			cursor = findPrintableLineEnd(
				buffer, cursor, frameEnd, MAX_CUSTOM_LOGIN_STRING_LENGTH);
		} else {
			if (cursor >= frameEnd) {
				return false;
			}
			final int encryptionVersion = buffer.getUnsignedByte(cursor++);
			if (encryptionVersion == 0) {
				cursor = findPrintableLineEnd(
					buffer, cursor, frameEnd, MAX_CUSTOM_LOGIN_STRING_LENGTH);
			} else if (encryptionVersion == 1) {
				cursor = skipBoundedBlock(buffer, cursor, frameEnd);
				if (cursor >= 0) {
					cursor = skipBoundedBlock(buffer, cursor, frameEnd);
				}
			} else if (encryptionVersion != 2) {
				return false;
			}
		}
		return cursor >= 0 && frameEnd - cursor >= 8;
	}

	private boolean isStructurallyValidCustomRegistration(
		ByteBuf buffer, int frameStart, int length) {
		final int frameEnd = frameStart + length + 2;
		int cursor = findPrintableLineEnd(
			buffer, frameStart + 3, frameEnd, MAX_CUSTOM_LOGIN_STRING_LENGTH);
		if (cursor < 0) {
			return false;
		}
		cursor = findPrintableLineEnd(
			buffer, cursor, frameEnd, MAX_CUSTOM_LOGIN_STRING_LENGTH);
		if (cursor < 0) {
			return false;
		}
		if (cursor == frameEnd) {
			return true;
		}
		cursor = findPrintableLineEnd(buffer, cursor, frameEnd, MAX_CUSTOM_EMAIL_LENGTH);
		return cursor == frameEnd || cursor >= 0
			&& findPrintableLineEnd(buffer, cursor, frameEnd, 32) == frameEnd;
	}

	private int findPrintableLineEnd(ByteBuf buffer, int start, int end, int maximumLength) {
		final int limit = Math.min(end, start + maximumLength + 1);
		for (int cursor = start; cursor < limit; cursor++) {
			final int value = buffer.getUnsignedByte(cursor);
			if (value == 10) {
				return cursor + 1;
			}
			if (value < 32 || value > 126) {
				return -1;
			}
		}
		return -1;
	}

	private int skipBoundedBlock(ByteBuf buffer, int start, int end) {
		if (end - start < 2) {
			return -1;
		}
		final int length = buffer.getUnsignedShort(start);
		if (length < 1 || length > 1024 || end - start - 2 < length) {
			return -1;
		}
		return start + 2 + length;
	}

	@Override
	protected void decodeLast(ChannelHandlerContext ctx, ByteBuf buffer,
		List<Object> out) throws Exception {
		decode(ctx, buffer, out);
		final ConnectionAttachment att = ctx.channel().attr(attachment).get();
		if (att == null || att.authenticClient == null
			|| att.authenticClient.get() != null || buffer.readableBytes() < 3) {
			return;
		}

		final int frameStart = buffer.readerIndex();
		final int length = buffer.getUnsignedShort(frameStart);
		final int opcode = buffer.getUnsignedByte(frameStart + 2);
		final int available = buffer.readableBytes();
		final boolean login = (opcode == 0 || opcode == 19)
			&& (available < 8 || hasCustomLoginPrefix(buffer, frameStart, opcode));
		final boolean registration = opcode == 2
			&& (available < 4
				|| hasCustomRegistrationPrefix(buffer, frameStart, length, available));
		final boolean candidate = (length == 1 && opcode == 19) || login || registration;
		if (candidate && length <= MAX_UNDECIDED_CUSTOM_FRAME_LENGTH) {
			throw new CorruptedFrameException(
				"Truncated undecided custom-client frame: expected "
					+ (length + 2) + " bytes but received " + available);
		}
	}

	private void addPacketToIncoming(List<Object> out, ConnectionAttachment att, Packet packet) {
		if (att.player != null && att.player.get() != null) {
			if (att.player.get().getWorld().getServer().getConfig().WANT_PCAP_LOGGING) {
				Packet copy = new Packet(packet.getID(), packet.getBuffer().copy());
				att.pcapLogger.get().addPacket(copy, false); // outgoing from client's perspective
			}
		}
		out.add(packet);
	}

	@Override
	public <T> Attribute<T> attr(AttributeKey<T> attributeKey) {
		return null;
	}

	@Override
	public <T> boolean hasAttr(AttributeKey<T> attributeKey) {
		return false;
	}
}
