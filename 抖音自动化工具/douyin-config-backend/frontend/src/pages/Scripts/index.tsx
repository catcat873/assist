/**
 * 话术模板管理页面
 */
import { useState } from 'react';
import { Tabs, Table, Button, Space, Switch, Modal, Form, Input, Popconfirm, Tag } from 'antd';
import { PlusOutlined } from '@ant-design/icons';
import { useScripts } from '@/hooks/useScripts';
import { SCRIPT_CATEGORIES } from '@/types/script';
import type { Script, ScriptCreate } from '@/types/script';

const { TextArea } = Input;

export const ScriptsPage = () => {
  const [activeCategory, setActiveCategory] = useState<string>('greeting');
  const { data, loading, createScript, updateScript, deleteScript } = useScripts(activeCategory);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingScript, setEditingScript] = useState<Script | null>(null);
  const [form] = Form.useForm();

  const columns = [
    {
      title: 'ID',
      dataIndex: 'id',
      key: 'id',
      width: 80,
    },
    {
      title: '话术内容',
      dataIndex: 'content',
      key: 'content',
      render: (text: string) => (
        <div style={{ maxWidth: 500, whiteSpace: 'pre-wrap' }}>{text}</div>
      ),
    },
    {
      title: '状态',
      dataIndex: 'enabled',
      key: 'enabled',
      width: 100,
      render: (enabled: boolean, record: Script) => (
        <Switch
          checked={enabled}
          onChange={(checked) => updateScript(record.id, { enabled: checked })}
        />
      ),
    },
    {
      title: '使用次数',
      dataIndex: 'usage_count',
      key: 'usage_count',
      width: 100,
    },
    {
      title: '操作',
      key: 'action',
      width: 150,
      render: (_: any, record: Script) => (
        <Space>
          <Button
            type="link"
            size="small"
            onClick={() => {
              setEditingScript(record);
              form.setFieldsValue(record);
              setModalOpen(true);
            }}
          >
            编辑
          </Button>
          <Popconfirm
            title="确定要删除吗？"
            onConfirm={() => deleteScript(record.id)}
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
      
      if (editingScript) {
        await updateScript(editingScript.id, values);
      } else {
        await createScript({ ...values, category: activeCategory } as ScriptCreate);
      }
      
      setModalOpen(false);
      form.resetFields();
      setEditingScript(null);
    } catch (error) {
      console.error('表单验证失败:', error);
    }
  };

  const tabItems = Object.entries(SCRIPT_CATEGORIES).map(([key, label]) => ({
    key,
    label,
    children: (
      <div>
        <div style={{ marginBottom: 16 }}>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => {
              setEditingScript(null);
              form.resetFields();
              form.setFieldValue('category', key);
              setModalOpen(true);
            }}
          >
            添加话术
          </Button>
          <Tag color="blue" style={{ marginLeft: 16 }}>
            共 {data.length} 条话术
          </Tag>
        </div>

        <Table
          columns={columns}
          dataSource={data}
          loading={loading}
          rowKey="id"
          pagination={false}
        />
      </div>
    ),
  }));

  return (
    <div>
      <Tabs
        activeKey={activeCategory}
        items={tabItems}
        onChange={setActiveCategory}
      />

      <Modal
        title={editingScript ? '编辑话术' : '添加话术'}
        open={modalOpen}
        onOk={handleSubmit}
        onCancel={() => {
          setModalOpen(false);
          form.resetFields();
          setEditingScript(null);
        }}
        okText="确定"
        cancelText="取消"
        width={600}
      >
        <Form form={form} layout="vertical">
          <Form.Item
            name="content"
            label="话术内容"
            rules={[{ required: true, message: '请输入话术内容' }]}
            extra="支持变量：{微信号}、{用户名}、{时间}"
          >
            <TextArea
              rows={6}
              placeholder="请输入话术内容，支持变量替换"
              showCount
              maxLength={200}
            />
          </Form.Item>

          <Form.Item name="enabled" label="状态" initialValue={true} valuePropName="checked">
            <Switch checkedChildren="启用" unCheckedChildren="禁用" />
          </Form.Item>

          <Form.Item name="remark" label="备注">
            <Input placeholder="请输入备注" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};
