/**
 * 意向关键词管理页面
 */
import { useState } from 'react';
import { Table, Button, Space, Switch, Modal, Form, Input, InputNumber, Select, Popconfirm, Tag } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useIntentKeywords } from '@/hooks/useIntentKeywords';
import { INTENT_CATEGORIES } from '@/types/intentKeyword';
import type { IntentKeyword, IntentKeywordCreate } from '@/types/intentKeyword';

export const IntentKeywordsPage = () => {
  const { data, loading, createKeyword, updateKeyword, deleteKeyword } = useIntentKeywords();
  const [modalOpen, setModalOpen] = useState(false);
  const [editingKeyword, setEditingKeyword] = useState<IntentKeyword | null>(null);
  const [form] = Form.useForm();

  const getCategoryColor = (category: string) => {
    const colors: Record<string, string> = {
      high: 'red',
      medium: 'orange',
      low: 'blue',
    };
    return colors[category] || 'default';
  };

  const columns = [
    {
      title: 'ID',
      dataIndex: 'id',
      key: 'id',
      width: 80,
    },
    {
      title: '关键词',
      dataIndex: 'keyword',
      key: 'keyword',
    },
    {
      title: '意向分数',
      dataIndex: 'score',
      key: 'score',
      width: 120,
      sorter: (a: IntentKeyword, b: IntentKeyword) => a.score - b.score,
      render: (score: number) => <Tag color="green">{score} 分</Tag>,
    },
    {
      title: '分类',
      dataIndex: 'category',
      key: 'category',
      width: 120,
      filters: Object.entries(INTENT_CATEGORIES).map(([key, label]) => ({
        text: label,
        value: key,
      })),
      onFilter: (value: any, record: IntentKeyword) => record.category === value,
      render: (category: string) => (
        <Tag color={getCategoryColor(category)}>
          {INTENT_CATEGORIES[category as keyof typeof INTENT_CATEGORIES]}
        </Tag>
      ),
    },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      width: 100,
      render: (enabled: boolean, record: IntentKeyword) => (
        <Switch
          checked={enabled}
          onChange={(checked) => updateKeyword(record.id, { enabled: checked })}
        />
      ),
    },
    {
      title: '匹配次数',
      dataIndex: 'match_count',
      key: 'match_count',
      width: 100,
      sorter: (a: IntentKeyword, b: IntentKeyword) => a.match_count - b.match_count,
    },
    {
      title: '操作',
      key: 'action',
      width: 150,
      render: (_: any, record: IntentKeyword) => (
        <Space>
          <Button
            type="link"
            size="small"
            onClick={() => {
              setEditingKeyword(record);
              form.setFieldsValue(record);
              setModalOpen(true);
            }}
          >
            编辑
          </Button>
          <Popconfirm
            title="确定要删除吗？"
            onConfirm={() => deleteKeyword(record.id)}
            okText="确定"
            cancelText="取消"
          >
            <Button type="link" danger size="small">
              删除
            </Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields();
      
      if (editingKeyword) {
        await updateKeyword(editingKeyword.id, values);
      } else {
        await createKeyword(values as IntentKeywordCreate);
      }
      
      setModalOpen(false);
      form.resetFields();
      setEditingKeyword(null);
    } catch (error) {
      console.error('表单验证失败:', error);
    }
  };

  // 按分类统计
  const stats = {
    high: data.filter((k) => k.category === 'high').length,
    medium: data.filter((k) => k.category === 'medium').length,
    low: data.filter((k) => k.category === 'low').length,
  };

  return (
    <div>
      <div style={{ marginBottom: 16, display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <Space>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => {
              setEditingKeyword(null);
              form.resetFields();
              setModalOpen(true);
            }}
          >
            添加关键词
          </Button>
          <Tag color="red">强意向: {stats.high}</Tag>
          <Tag color="orange">中意向: {stats.medium}</Tag>
          <Tag color="blue">弱意向: {stats.low}</Tag>
        </Space>
      </div>

      <Table
        columns={columns}
        dataSource={data}
        loading={loading}
        rowKey="id"
        pagination={{
          showSizeChanger: true,
          showTotal: (total) => `共 ${total} 条`,
        }}
      />

      <Modal
        title={editingKeyword ? '编辑意向关键词' : '添加意向关键词'}
        open={modalOpen}
        onOk={handleSubmit}
        onCancel={() => {
          setModalOpen(false);
          form.resetFields();
          setEditingKeyword(null);
        }}
        okText="确定"
        cancelText="取消"
      >
        <Form form={form} layout="vertical">
          <Form.Item
            name="keyword"
            label="关键词"
            rules={[{ required: true, message: '请输入关键词' }]}
          >
            <Input placeholder="请输入关键词" />
          </Form.Item>

          <Form.Item
            name="score"
            label="意向分数"
            rules={[{ required: true, message: '请输入意向分数' }]}
            extra="分数越高表示意向越强（1-100）"
          >
            <InputNumber min={1} max={100} style={{ width: '100%' }} />
          </Form.Item>

          <Form.Item
            name="category"
            label="分类"
            rules={[{ required: true, message: '请选择分类' }]}
          >
            <Select placeholder="请选择分类">
              {Object.entries(INTENT_CATEGORIES).map(([key, label]) => (
                <Select.Option key={key} value={key}>
                  {label}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item name="enabled" label="状态" initialValue={true} valuePropName="checked">
            <Switch checkedChildren="启用" unCheckedChildren="禁用" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};
